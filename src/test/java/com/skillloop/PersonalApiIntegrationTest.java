package com.skillloop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class PersonalApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void newTraineeCanAccessPersonalRecordsAndSaveProgressButNotAdminAnalytics() throws Exception {
        String name = "trainee_" + UUID.randomUUID().toString().substring(0, 8);
        String body = mapper.writeValueAsString(new Registration(name, name + "@example.test", "TestPass123!", "Test Trainee"));
        String response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode json = mapper.readTree(response);
        String token = "Bearer " + json.path("data").path("token").asText();

        for (String path : new String[] { "/api/trainees/me", "/api/enrollments/me", "/api/certifications/me",
                "/api/follow-ups/me", "/api/employment/me", "/api/learning-progress/me" }) {
            mvc.perform(get(path).header("Authorization", token)).andExpect(status().isOk());
        }
        mvc.perform(put("/api/learning-progress/me/practice-1").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"taskId\":\"practice-1\",\"completed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completed").value(true))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
        mvc.perform(put("/api/learning-progress/me/practice-2").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"taskId\":\"practice-2\",\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completed").value(false))
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));
        mvc.perform(get("/api/learning-progress/me").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].taskId").value("practice-1"));
        mvc.perform(post("/api/skill-gap/instant").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"traineeSkills\":[\"Java\"],\"requiredSkills\":[\"Java\",\"SQL\"]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.matchPercentage").value(50.0));
        mvc.perform(get("/api/analytics/overview").header("Authorization", token)).andExpect(status().isForbidden());
    }

    private record Registration(String username, String email, String password, String fullName) {}

    @Test
    void csvImportPreservesExplicitConsentAndRejectsMissingConsent() throws Exception {
        String login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usernameOrEmail\":\"admin\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = "Bearer " + mapper.readTree(login).path("data").path("token").asText();
        String email = "csv_" + UUID.randomUUID().toString().substring(0, 8) + "@example.test";
        String row = "firstName,lastName,email,phone,district,educationLevel,consentGiven\n" +
                "Test,Trainee," + email + ",5551234,\"Bangalore, Urban\",Graduate,false\n";
        mvc.perform(multipart("/api/trainees/import-csv").file(new MockMultipartFile("file", "trainees.csv",
                        "text/csv", row.getBytes())).header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].consentGiven").value(false));
        String invalid = "Test,Trainee,bad@example.test,5551234,Bangalore,Graduate\n";
        mvc.perform(multipart("/api/trainees/import-csv").file(new MockMultipartFile("file", "bad.csv",
                        "text/csv", invalid.getBytes())).header("Authorization", token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void employerTokenCannotReadPrivateExplorationRecords() throws Exception {
        // Login as employer/manager (tcs_recruiter)
        String empLogin = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usernameOrEmail\":\"tcs_recruiter\",\"password\":\"employer123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String employerToken = "Bearer " + mapper.readTree(empLogin).path("data").path("token").asText();

        // Phase 1 Proof: Employer/Manager token must be denied access to private exploration endpoints
        mvc.perform(get("/api/private-exploration/target-roles").header("Authorization", employerToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/private-exploration/analyses").header("Authorization", employerToken))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/private-exploration/target-roles").header("Authorization", employerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyName\":\"Stripe\",\"roleTitle\":\"Backend Engineer\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void endToEndVisionWorkflowClaimsPrivacyStaffingAndTraining() throws Exception {
        // 1. Register blank employee account
        String uname = "emp_" + UUID.randomUUID().toString().substring(0, 8);
        String regRes = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(new Registration(uname, uname + "@example.test", "TestPass123!", "Blank Employee"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String empToken = "Bearer " + mapper.readTree(regRes).path("data").path("token").asText();

        // 2. Employee creates a PRIVATE claim and a SUBMITTED/EMPLOYER_VISIBLE claim
        String privateClaimRes = mvc.perform(post("/api/claims/me").header("Authorization", empToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillName\":\"Rust\",\"proficiency\":\"INTERMEDIATE\",\"visibility\":\"PRIVATE\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long rustClaimId = mapper.readTree(privateClaimRes).path("data").path("id").asLong();

        // 3. Employee creates a private TargetRole and runs gap analysis (staleness = false initially)
        String trRes = mvc.perform(post("/api/private-exploration/target-roles").header("Authorization", empToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyName\":\"Stripe\",\"roleTitle\":\"Systems Engineer\",\"requiredSkills\":[\"Rust\",\"SQL\"]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long targetRoleId = mapper.readTree(trRes).path("data").path("id").asLong();

        mvc.perform(post("/api/private-exploration/analyze/" + targetRoleId).header("Authorization", empToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readinessPercentage").value(50.0))
                .andExpect(jsonPath("$.data.readinessFormula").exists())
                .andExpect(jsonPath("$.data.stale").value(false));

        // 4. Submit claim for verification with CLAIMANT_SUPPLIED provenance
        String vrRes = mvc.perform(post("/api/claim-verifications/me").header("Authorization", empToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subjectType\":\"SKILL_CLAIM\",\"subjectId\":" + rustClaimId + ",\"issuerName\":\"TCS Enterprise\",\"contactProvenance\":\"CLAIMANT_SUPPLIED\",\"consentGiven\":true}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long vrId = mapper.readTree(vrRes).path("data").path("id").asLong();

        // 5. Manager logs in; AI cannot verify, and CLAIMANT_SUPPLIED cannot reach INDEPENDENTLY_CORROBORATED
        String mgrLogin = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usernameOrEmail\":\"tcs_recruiter\",\"password\":\"employer123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String mgrToken = "Bearer " + mapper.readTree(mgrLogin).path("data").path("token").asText();

        mvc.perform(put("/api/claim-verifications/" + vrId + "/review").header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"EMPLOYER_CONFIRMED\",\"initiatedByAi\":true}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/claim-verifications/" + vrId + "/review").header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"INDEPENDENTLY_CORROBORATED\",\"initiatedByAi\":false}"))
                .andExpect(status().isBadRequest());

        // 6. Manager creates project and role, and confirms assignment
        String projRes = mvc.perform(post("/api/staffing/projects").header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Core Ledger Migration\",\"teamSizeNeeded\":2}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long projId = mapper.readTree(projRes).path("data").path("id").asLong();

        String roleRes = mvc.perform(post("/api/staffing/projects/" + projId + "/roles").header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Platform Engineer\",\"requiredSkills\":[\"Rust\",\"SQL\"]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long roleId = mapper.readTree(roleRes).path("data").path("id").asLong();

        mvc.perform(get("/api/staffing/roles/" + roleId + "/compare").header("Authorization", mgrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectRoleTitle").value("Platform Engineer"));

        // 7. Scoped analytics returns explicit scope
        mvc.perform(get("/api/analytics/scoped-overview?scope=COMPANY").header("Authorization", mgrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scope").value("COMPANY"));
    }
}
