package com.skillloop.staffing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:bench_int_v4_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "skillloop.seed.enabled=true"
})
class BenchIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TraineeRepository traineeRepository;

    private String login(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("usernameOrEmail", username, "password", password))))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }

    @Test
    void traineeIsBlockedFromSyncAndAlertDispatch() throws Exception {
        String traineeToken = login("dhanush", "trainee123");

        mockMvc.perform(post("/api/staffing/bench/sync/csv")
                        .header("Authorization", "Bearer " + traineeToken).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("csvContent", "employeeEmail,projectName\na@b.com,P1"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/staffing/bench/alerts/dispatch")
                        .header("Authorization", "Bearer " + traineeToken).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void csvAndWebhookSyncEnforcesTenantScopeAnd14DayAntiHoardingCap() throws Exception {
        String token = login("tcs_recruiter", "employer123");
        JsonNode overview = objectMapper.readTree(mockMvc.perform(get("/api/staffing/bench/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        String orgEmpEmail = overview.path("roster").get(0).path("employeeEmail").asText();
        long orgEmpId = overview.path("roster").get(0).path("employeeId").asLong();
        Trainee orgEmp = traineeRepository.findById(orgEmpId).orElseThrow();
        Long tcsOrgId = orgEmp.getOrganization().getId();

        String foreignEmail = traineeRepository.findAll().stream()
                .filter(t -> t.getEmail() != null && (t.getOrganization() == null || !tcsOrgId.equals(t.getOrganization().getId())))
                .map(Trainee::getEmail)
                .findFirst().orElse("foreign@othercorp.example");

        LocalDate endIn12Days = LocalDate.now().plusDays(12);
        String csv = "employeeEmail,projectName,roleTitle,decision,allocationPercent,startDate,endDate,softLockDays,holdReason\n"
                + orgEmpEmail + ",Runn Synced Core,Java Architect,ASSIGNED,60," + LocalDate.now() + "," + endIn12Days + ",,Synced from Runn\n"
                + orgEmpEmail + ",Hoarded Pipeline,Lead Dev,PROPOSED,20," + LocalDate.now() + "," + endIn12Days + ",25,Exceeds 14d cap\n"
                + foreignEmail + ",Cross Tenant Attempt,Dev,ASSIGNED,50," + LocalDate.now() + "," + endIn12Days + ",,Should reject\n";

        JsonNode csvRes = objectMapper.readTree(mockMvc.perform(post("/api/staffing/bench/sync/csv")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("sourceSystem", "RUNN_CSV", "csvContent", csv))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        assertThat(csvRes.path("syncedCount").asInt()).isEqualTo(1);
        assertThat(csvRes.path("rejectedCount").asInt()).isEqualTo(2);

        // Structured webhook sync adds a valid 1-day 20% soft-lock -> total used 80%
        JsonNode hookRes = objectMapper.readTree(mockMvc.perform(post("/api/staffing/bench/sync/webhook")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceSystem", "JIRA_PLANNER",
                                "records", List.of(Map.of(
                                        "employeeEmail", orgEmpEmail,
                                        "projectName", "Jira Sprint Hold",
                                        "roleTitle", "API Reviewer",
                                        "decision", "PROPOSED",
                                        "allocationPercent", 20,
                                        "softLockDays", 1,
                                        "holdReason", "Awaiting sprint sign-off"))))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        assertThat(hookRes.path("syncedCount").asInt()).isEqualTo(1);

        // Dry-run Slack & Teams alert dispatch must catch both expiring hold (<=48h) and roll-off (<=30d)
        JsonNode slackRes = objectMapper.readTree(mockMvc.perform(post("/api/staffing/bench/alerts/dispatch")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "channel", "SLACK", "dryRun", true,
                                "holdExpiryWindowHours", 48, "rollOffHorizonDays", 30))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        assertThat(slackRes.path("totalAlerts").asInt()).isGreaterThanOrEqualTo(2);
        assertThat(slackRes.path("formattedPayload").asText()).contains("SOFT_LOCK_EXPIRING_SOON");
        assertThat(slackRes.path("formattedPayload").asText()).contains("ROLLING_OFF_SOON");

        JsonNode teamsRes = objectMapper.readTree(mockMvc.perform(post("/api/staffing/bench/alerts/dispatch")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("channel", "TEAMS", "dryRun", true))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        assertThat(teamsRes.path("formattedPayload").asText()).contains("MessageCard");
    }

    @Test
    void alertDispatchBlocksSsrfAndNonHttpsWebhooks() throws Exception {
        String token = login("tcs_recruiter", "employer123");

        for (String unsafeUrl : List.of(
                "http://hooks.slack.com/services/insecure",
                "https://localhost:8080/api/auth/me",
                "https://127.0.0.1/internal",
                "https://169.254.169.254/latest/meta-data/")) {
            mockMvc.perform(post("/api/staffing/bench/alerts/dispatch")
                            .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "channel", "SLACK", "dryRun", false, "webhookUrl", unsafeUrl))))
                    .andExpect(status().is4xxClientError());
        }
    }
}