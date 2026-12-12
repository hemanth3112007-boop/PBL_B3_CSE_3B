package com.skillloop.staffing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:bench_v2_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "skillloop.seed.enabled=true"
})
class BenchCapacityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AssignmentRepository assignmentRepository;

    private String login(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("usernameOrEmail", username, "password", password))))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }

    @Test
    void traineeIsBlockedFromBenchOverview() throws Exception {
        mockMvc.perform(get("/api/staffing/bench/overview")
                        .header("Authorization", "Bearer " + login("dhanush", "trainee123")))
                .andExpect(status().isForbidden());
    }

    @Test
    void softLockEnforces14DayCapOverbookingGuardAndRollOffRelease() throws Exception {
        String token = login("tcs_recruiter", "employer123");
        JsonNode overview = objectMapper.readTree(mockMvc.perform(get("/api/staffing/bench/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        long empId = overview.path("roster").get(0).path("employeeId").asLong();
        int initialFree = overview.path("roster").get(0).path("freeCapacityPercent").asInt();

        long projId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/projects")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Bench Horizon Project", "startDate", LocalDate.now().toString(),
                                "endDate", LocalDate.now().plusDays(15).toString(), "teamSizeNeeded", 2))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        long roleId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/projects/" + projId + "/roles")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Backend Engineer", "requiredSkills", List.of("SQL", "Python"), "minAvailabilityPercent", 50))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        // >14 days rejected
        mockMvc.perform(post("/api/staffing/bench/soft-lock")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "projectRoleId", roleId, "employeeId", empId,
                                "allocationPercent", 60, "durationDays", 20, "holdReason", "Past 14-day cap"))))
                .andExpect(status().is4xxClientError());

        // Valid 14-day 60% soft-lock
        long holdId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/bench/soft-lock")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "projectRoleId", roleId, "employeeId", empId,
                                "allocationPercent", 60, "durationDays", 14, "holdReason", "Pending SOW"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("assignmentId").asLong();

        // Overbooking rejected (50% > 40% remaining)
        mockMvc.perform(post("/api/staffing/bench/soft-lock")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "projectRoleId", roleId, "employeeId", empId,
                                "allocationPercent", 50, "durationDays", 7, "holdReason", "Overbook"))))
                .andExpect(status().is4xxClientError());

        // Convert to ASSIGNED -> triggers rolling-off-soon (15d <= 30d)
        mockMvc.perform(post("/api/staffing/bench/soft-locks/" + holdId + "/convert")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        JsonNode afterConvert = objectMapper.readTree(mockMvc.perform(get("/api/staffing/bench/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(afterConvert.path("rollingOffSoonCount").asInt()).isGreaterThanOrEqualTo(1);

        // Release -> restores initial free capacity
        mockMvc.perform(post("/api/staffing/bench/allocations/" + holdId + "/release")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Early wrap-up"))))
                .andExpect(status().isOk());

        JsonNode afterRelease = objectMapper.readTree(mockMvc.perform(get("/api/staffing/bench/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        int restoredFree = -1;
        for (JsonNode r : afterRelease.path("roster")) {
            if (r.path("employeeId").asLong() == empId) restoredFree = r.path("freeCapacityPercent").asInt();
        }
        assertThat(restoredFree).isEqualTo(initialFree);
    }

    @Test
    void expiredSoftLockCannotBeConvertedAndSweepsCleanly() throws Exception {
        String token = login("tcs_recruiter", "employer123");
        long empId = objectMapper.readTree(mockMvc.perform(get("/api/staffing/bench/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .path("data").path("roster").get(0).path("employeeId").asLong();

        long projId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/projects")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Expiry Audit Project", "teamSizeNeeded", 1))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        long roleId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/projects/" + projId + "/roles")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Data Engineer", "requiredSkills", List.of("SQL")))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        long holdId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/bench/soft-lock")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "projectRoleId", roleId, "employeeId", empId,
                                "allocationPercent", 40, "durationDays", 7, "holdReason", "Tentative"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("assignmentId").asLong();

        Assignment entity = assignmentRepository.findById(holdId).orElseThrow();
        entity.setSoftLockExpiresAt(LocalDateTime.now().minusDays(2));
        assignmentRepository.save(entity);

        mockMvc.perform(post("/api/staffing/bench/soft-locks/" + holdId + "/convert")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().is4xxClientError());

        mockMvc.perform(post("/api/staffing/bench/soft-locks/sweep-expired")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }
}