package com.skillloop.staffing;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillloop.claims.ClaimEnums;
import com.skillloop.claims.SkillClaim;
import com.skillloop.claims.SkillClaimRepository;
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
        "spring.datasource.url=jdbc:h2:mem:halflife_v2_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "skillloop.seed.enabled=true"
})
class CapabilityHalfLifeIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SkillClaimRepository skillClaimRepository;

    private String login(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("usernameOrEmail", username, "password", password))))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }

    @Test
    void rollOffCaptureRefreshesSkillsToProjectDeliveredAndHot() throws Exception {
        String token = login("tcs_recruiter", "employer123");
        JsonNode overview = objectMapper.readTree(mockMvc.perform(get("/api/staffing/bench/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        long empId = overview.path("roster").get(0).path("employeeId").asLong();

        long projId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/projects")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Payments Ledger Core", "startDate", LocalDate.now().toString(),
                                "endDate", LocalDate.now().plusDays(45).toString(), "teamSizeNeeded", 2))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        long roleId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/projects/" + projId + "/roles")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Backend Dev", "requiredSkills", List.of("PostgreSQL")))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        long assignId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/assignments")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "projectRoleId", roleId, "employeeId", empId, "decision", "ASSIGNED",
                                "allocationPercent", 100, "rationale", "Core payments delivery"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/staffing/bench/allocations/" + assignId + "/release")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reason", "Milestone 2 shipped",
                                "deliveredSkills", List.of("PostgreSQL", "Docker"),
                                "deliverableSummary", "Shipped partitioned ledger tables and Docker compose pipeline",
                                "artifactUrl", "https://github.com/org/payments-ledger/pull/42"))))
                .andExpect(status().isOk());

        JsonNode after = objectMapper.readTree(mockMvc.perform(get("/api/staffing/bench/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        boolean foundHotDelivered = false;
        for (JsonNode row : after.path("roster")) {
            if (row.path("employeeId").asLong() == empId) {
                for (JsonNode badge : row.path("skillFreshness")) {
                    if ("PostgreSQL".equalsIgnoreCase(badge.path("skillName").asText())
                            && "PROJECT_DELIVERED".equals(badge.path("verificationDepth").asText())
                            && "HOT".equals(badge.path("freshnessBand").asText())) {
                        foundHotDelivered = true;
                    }
                }
            }
        }
        assertThat(foundHotDelivered).isTrue();
    }

    @Test
    void dormantClaimIsFlaggedUncertainInComparisonAndBenchOverview() throws Exception {
        String token = login("tcs_recruiter", "employer123");
        JsonNode overview = objectMapper.readTree(mockMvc.perform(get("/api/staffing/bench/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        long empId = -1;
        String targetSkill = null;
        for (JsonNode row : overview.path("roster")) {
            if (row.path("skillFreshness").size() > 0) {
                empId = row.path("employeeId").asLong();
                targetSkill = row.path("skillFreshness").get(0).path("skillName").asText();
                break;
            }
        }
        assertThat(empId).isGreaterThan(0);

        String finalSkill = targetSkill;
        List<SkillClaim> claims = skillClaimRepository.findByEmployeeIdAndVisibility(empId, ClaimEnums.VisibilityState.EMPLOYER_VISIBLE);
        SkillClaim aged = claims.stream().filter(c -> c.getSkill().getName().equalsIgnoreCase(finalSkill)).findFirst().orElseThrow();
        aged.setVerificationStatus(ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED);
        aged.setLastVerifiedAt(LocalDateTime.now().minusDays(320));
        skillClaimRepository.save(aged);

        JsonNode refreshed = objectMapper.readTree(mockMvc.perform(get("/api/staffing/bench/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertThat(refreshed.path("totalDormantSkillsCount").asInt()).isGreaterThanOrEqualTo(1);

        long projId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/projects")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Freshness Audit", "teamSizeNeeded", 1))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        long roleId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/projects/" + projId + "/roles")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Specialist", "requiredSkills", List.of(finalSkill)))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        JsonNode comp = objectMapper.readTree(mockMvc.perform(get("/api/staffing/roles/" + roleId + "/compare")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        boolean flaggedDormantUncertain = false;
        for (JsonNode c : comp.path("candidates")) {
            if (c.path("employeeId").asLong() == empId) {
                for (JsonNode u : c.path("uncertainRequirements")) {
                    if (finalSkill.equalsIgnoreCase(u.path("skillName").asText())
                            && "DORMANT".equals(u.path("freshnessBand").asText())) {
                        flaggedDormantUncertain = true;
                    }
                }
            }
        }
        assertThat(flaggedDormantUncertain).isTrue();
    }

    @Test
    void rollOffCaptureRejectsUnsafeArtifactUrlAndBlocksTrainees() throws Exception {
        String employerToken = login("tcs_recruiter", "employer123");
        String traineeToken = login("dhanush", "trainee123");

        mockMvc.perform(post("/api/staffing/bench/allocations/1/release")
                        .header("Authorization", "Bearer " + traineeToken).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Unauthorized"))))
                .andExpect(status().isForbidden());

        long empId = objectMapper.readTree(mockMvc.perform(get("/api/staffing/bench/overview")
                        .header("Authorization", "Bearer " + employerToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .path("data").path("roster").get(0).path("employeeId").asLong();

        long projId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/projects")
                        .header("Authorization", "Bearer " + employerToken).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "URL Safety Proj", "teamSizeNeeded", 1))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        long roleId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/projects/" + projId + "/roles")
                        .header("Authorization", "Bearer " + employerToken).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Engineer", "requiredSkills", List.of("SQL")))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        long assignId = objectMapper.readTree(mockMvc.perform(post("/api/staffing/assignments")
                        .header("Authorization", "Bearer " + employerToken).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "projectRoleId", roleId, "employeeId", empId, "decision", "ASSIGNED",
                                "rationale", "Safety check"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/staffing/bench/allocations/" + assignId + "/release")
                        .header("Authorization", "Bearer " + employerToken).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "deliveredSkills", List.of("SQL"),
                                "artifactUrl", "javascript:alert(1)"))))
                .andExpect(status().is4xxClientError());
    }
}