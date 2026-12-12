package com.skillloop.defense;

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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:defense_v2_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "skillloop.seed.enabled=true"
})
class DefenseGateIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private String login(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("usernameOrEmail", username, "password", password))))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }

    @Test
    void employerAndAdminAreBlockedFromPrivateDefenseSandbox() throws Exception {
        String employerToken = login("tcs_recruiter", "employer123");
        String adminToken = login("admin", "admin123");

        mockMvc.perform(get("/api/private-defense/sessions")
                        .header("Authorization", "Bearer " + employerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/private-defense/sessions")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void failedDefenseStaysPrivateAndCannotBePromoted() throws Exception {
        String token = login("dhanush", "trainee123");

        JsonNode started = objectMapper.readTree(mockMvc.perform(post("/api/private-defense/sessions")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "skillName", "PostgreSQL",
                                "workTitle", "Ledger Transaction Service",
                                "artifactSnippet", "UPDATE accounts SET balance = balance - 100 WHERE id = ?; INSERT INTO ledger_entries VALUES (...);",
                                "aiAssistedDisclosure", true))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        long sessionId = started.path("id").asLong();
        assertThat(started.path("questions").size()).isEqualTo(3);

        // Submit weak one-word answers -> NEEDS_STUDY
        JsonNode graded = objectMapper.readTree(mockMvc.perform(post("/api/private-defense/sessions/" + sessionId + "/submit")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("answers", List.of(
                                Map.of("questionId", "Q1", "answer", "idk"),
                                Map.of("questionId", "Q2", "answer", "fast"),
                                Map.of("questionId", "Q3", "answer", "safe"))))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        assertThat(graded.path("status").asText()).isEqualTo("NEEDS_STUDY");
        assertThat(graded.path("employerVisible").asBoolean()).isFalse();

        // Promotion of failed session must be blocked
        mockMvc.perform(post("/api/private-defense/sessions/" + sessionId + "/promote")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void passedDefensePromotesEvidenceWithoutAutoConfirmingSkillClaim() throws Exception {
        String token = login("dhanush", "trainee123");

        // Create a PRIVATE claim first
        JsonNode claim = objectMapper.readTree(mockMvc.perform(post("/api/claims/me")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "skillName", "PostgreSQL",
                                "proficiency", "INTERMEDIATE",
                                "visibility", "PRIVATE"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        long claimId = claim.path("id").asLong();

        JsonNode started = objectMapper.readTree(mockMvc.perform(post("/api/private-defense/sessions")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "skillClaimId", claimId,
                                "skillName", "PostgreSQL",
                                "workTitle", "Ledger Partitioning PR #19",
                                "artifactSnippet", "SELECT * FROM ledger WHERE org_id = ? FOR UPDATE; -- transactional update across accounts",
                                "artifactUrl", "https://github.com/org/ledger/pull/19",
                                "aiAssistedDisclosure", true))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        long sessionId = started.path("id").asLong();

        JsonNode graded = objectMapper.readTree(mockMvc.perform(post("/api/private-defense/sessions/" + sessionId + "/submit")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("answers", List.of(
                                Map.of("questionId", "Q1", "answer", "Concurrent writes cause a lost-update race condition under READ COMMITTED, so we wrap the debit in an atomic transaction using SELECT FOR UPDATE row locks, unique idempotent keys, and rollback on conflict."),
                                Map.of("questionId", "Q2", "answer", "An N+1 query or sequential full table scan occurs when lazy JPA associations run inside loops; we add a composite B-tree index on (org_id, created_at), switch to a join fetch batch query, and verify latency via EXPLAIN ANALYZE."),
                                Map.of("questionId", "Q3", "answer", "We prevent cross-tenant leakage by deriving tenant scope strictly from the JWT principal, enforcing ownership checks that return 403 on foreign org IDs, and binding parameterized SQL queries to block injection."))))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        assertThat(graded.path("status").asText()).isEqualTo("PASSED");
        assertThat(graded.path("comprehensionScore").asInt()).isGreaterThanOrEqualTo(70);

        // Explicitly promote passed proof
        JsonNode promoted = objectMapper.readTree(mockMvc.perform(post("/api/private-defense/sessions/" + sessionId + "/promote")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        assertThat(promoted.path("status").asText()).isEqualTo("PROMOTED");
        assertThat(promoted.path("promotedEvidenceId").asLong()).isGreaterThan(0);

        // Verify AI NEVER auto-confirmed the SkillClaim, and ASSESSMENT evidence is attached
        JsonNode claims = objectMapper.readTree(mockMvc.perform(get("/api/claims/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");

        JsonNode updatedClaim = null;
        for (JsonNode c : claims) {
            if (c.path("id").asLong() == claimId) updatedClaim = c;
        }
        assertThat(updatedClaim).isNotNull();
        assertThat(updatedClaim.path("verificationStatus").asText()).isEqualTo("UNVERIFIED");
        assertThat(updatedClaim.path("evidences").size()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void unsafeArtifactUrlIsRejected() throws Exception {
        String token = login("dhanush", "trainee123");
        mockMvc.perform(post("/api/private-defense/sessions")
                        .header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "skillName", "React",
                                "workTitle", "XSS Test",
                                "artifactSnippet", "export function Card({ title }: { title: string }) { return <div>{title}</div>; }",
                                "artifactUrl", "javascript:alert(1)"))))
                .andExpect(status().is4xxClientError());
    }
}