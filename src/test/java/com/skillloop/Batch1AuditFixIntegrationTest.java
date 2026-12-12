package com.skillloop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class Batch1AuditFixIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("usernameOrEmail", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + mapper.readTree(body).path("data").path("token").asText();
    }

    private String registerTrainee(String prefix) throws Exception {
        String u = prefix + "_" + UUID.randomUUID().toString().substring(0, 8);
        String body = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "username", u, "email", u + "@example.test",
                                "password", "TestPass123!", "fullName", "Audit User"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + mapper.readTree(body).path("data").path("token").asText();
    }

    @Test
    void extractDocumentTextEndpointWorksWithExpandedMultiDomainSkills() throws Exception {
        String token = login("dhanush", "trainee123");
        String jd = "Rolls-Royce Systems Officer: Experience with Systems Engineering, Requirements Management, MATLAB, Simulink, Safety Engineering, Rust, Kafka, and Go.";
        MockMultipartFile file = new MockMultipartFile("file", "rr-systems-officer.txt", "text/plain", jd.getBytes());

        String body = mvc.perform(multipart("/api/skills/extract-document-text")
                        .file(file)
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fileName").value("rr-systems-officer.txt"))
                .andExpect(jsonPath("$.data.wordCount").isNumber())
                .andReturn().getResponse().getContentAsString();

        JsonNode skills = mapper.readTree(body).path("data").path("extractedSkills");
        assertThat(skills.toString()).contains("Systems Engineering", "MATLAB", "Rust", "Kafka", "Go");

        // Empty file rejected
        MockMultipartFile empty = new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]);
        mvc.perform(multipart("/api/skills/extract-document-text")
                        .file(empty)
                        .header("Authorization", token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void longJobDescriptionOver4000CharsDoesNotCrashTargetRoleAndForeignAccessReturns403() throws Exception {
        String ownerToken = registerTrainee("owner");
        String otherToken = registerTrainee("other");
        String hugeJd = "Seeking Java, Spring Boot, PostgreSQL, and Docker engineer. " + "Detailed responsibilities. ".repeat(220);
        assertThat(hugeJd.length()).isGreaterThan(4500);

        String created = mvc.perform(post("/api/private-exploration/target-roles")
                        .header("Authorization", ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "companyName", "Rolls-Royce",
                                "roleTitle", "Systems Engineer",
                                "jobDescriptionText", hugeJd))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        long roleId = mapper.readTree(created).path("data").path("id").asLong();
        assertThat(mapper.readTree(created).path("data").path("jobDescriptionText").asText().length()).isLessThanOrEqualTo(4000);

        // Foreign trainee analyzing someone else's private TargetRole must get 403 Forbidden
        mvc.perform(post("/api/private-exploration/analyze/" + roleId)
                        .header("Authorization", otherToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void traineeCannotSpoofRecordedByStaffAndSsrfBlocksCgnatAndIpv6Ula() throws Exception {
        String dhanushToken = login("dhanush", "trainee123");
        String followUps = mvc.perform(get("/api/follow-ups/me").header("Authorization", dhanushToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long followUpId = mapper.readTree(followUps).path("data").get(0).path("id").asLong();

        mvc.perform(post("/api/follow-ups/" + followUpId + "/respond")
                        .header("Authorization", dhanushToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "responseStatus", "RESPONDED",
                                "reportedStatus", "EMPLOYED",
                                "recordedByStaff", "SpoofedAdmin"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recordedByStaff").doesNotExist());

        // CGNAT and IPv6 ULA webhook URLs blocked
        String mgrToken = login("tcs_recruiter", "employer123");
        for (String url : new String[] { "https://100.64.0.1/webhook", "https://[fd00::1]/webhook" }) {
            mvc.perform(post("/api/staffing/bench/alerts/dispatch")
                            .header("Authorization", mgrToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(Map.of(
                                    "channel", "SLACK", "dryRun", false, "webhookUrl", url))))
                    .andExpect(status().isBadRequest());
        }
    }
}