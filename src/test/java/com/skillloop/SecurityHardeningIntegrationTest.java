package com.skillloop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityHardeningIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usernameOrEmail\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + mapper.readTree(body).path("data").path("token").asText();
    }

    private String registerTrainee(String prefix) throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String username = prefix + "_" + suffix;
        String body = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"email\":\"" + username + "@example.test\",\"password\":\"TestPass123!\",\"fullName\":\"Test User\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + mapper.readTree(body).path("data").path("token").asText();
    }

    @Test
    void unauthenticatedAuthMeReturns401Not500() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void employerPrivacyAndScopeBoundariesEnforced() throws Exception {
        String mgrToken = login("tcs_recruiter", "employer123");

        // Employer blocked from private learning progress
        mvc.perform(get("/api/learning-progress/me").header("Authorization", mgrToken))
                .andExpect(status().isForbidden());

        // Employer blocked from INSTITUTE-scoped analytics
        mvc.perform(get("/api/analytics/scoped-overview?scope=INSTITUTE").header("Authorization", mgrToken))
                .andExpect(status().isForbidden());

        // Employer allowed on COMPANY-scoped staffing analytics
        mvc.perform(get("/api/analytics/company-staffing").header("Authorization", mgrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scope").value("COMPANY"));

        // Cross-tenant isolation: manager cannot view an employee outside their organization
        String outsiderToken = registerTrainee("outsider");
        String outsiderProfile = mvc.perform(get("/api/trainees/me").header("Authorization", outsiderToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long outsiderId = mapper.readTree(outsiderProfile).path("data").path("id").asLong();

        mvc.perform(get("/api/employer/employees/" + outsiderId).header("Authorization", mgrToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void crossUserClaimVerificationIdorAndPrivateEvidenceLeakBlocked() throws Exception {
        String outsiderToken = registerTrainee("victim");
        String dhanushToken = login("dhanush", "trainee123");
        String mgrToken = login("tcs_recruiter", "employer123");

        // Victim creates a PRIVATE claim
        String claimBody = mvc.perform(post("/api/claims/me").header("Authorization", outsiderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillName\":\"Go\",\"proficiency\":\"INTERMEDIATE\",\"visibility\":\"PRIVATE\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long victimClaimId = mapper.readTree(claimBody).path("data").path("id").asLong();

        // Another user cannot request verification on victim's claim
        mvc.perform(post("/api/claim-verifications/me").header("Authorization", dhanushToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subjectType\":\"SKILL_CLAIM\",\"subjectId\":" + victimClaimId + ",\"issuerName\":\"TCS Enterprise\",\"consentGiven\":true,\"visibilityChoice\":\"EMPLOYER_VISIBLE\"}"))
                .andExpect(status().isForbidden());

        // Dhanush creates EMPLOYER_VISIBLE claim with both PRIVATE and EMPLOYER_VISIBLE evidence
        String dhanushClaimRes = mvc.perform(post("/api/claims/me").header("Authorization", dhanushToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillName\":\"Kubernetes\",\"proficiency\":\"INTERMEDIATE\",\"visibility\":\"EMPLOYER_VISIBLE\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long dhanushClaimId = mapper.readTree(dhanushClaimRes).path("data").path("id").asLong();

        mvc.perform(post("/api/claims/me/evidence").header("Authorization", dhanushToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillClaimId\":" + dhanushClaimId + ",\"evidenceType\":\"WORK_SAMPLE\",\"title\":\"SECRET_PRIVATE_DRAFT\",\"visibility\":\"PRIVATE\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/claims/me/evidence").header("Authorization", dhanushToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillClaimId\":" + dhanushClaimId + ",\"evidenceType\":\"WORK_SAMPLE\",\"title\":\"PUBLIC_K8S_PORTFOLIO\",\"visibility\":\"EMPLOYER_VISIBLE\"}"))
                .andExpect(status().isOk());

        String dhanushProfile = mvc.perform(get("/api/trainees/me").header("Authorization", dhanushToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long dhanushId = mapper.readTree(dhanushProfile).path("data").path("id").asLong();

        // Employer profile view must include PUBLIC evidence and never leak PRIVATE evidence
        mvc.perform(get("/api/employer/employees/" + dhanushId).header("Authorization", mgrToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PUBLIC_K8S_PORTFOLIO")))
                .andExpect(content().string(not(containsString("SECRET_PRIVATE_DRAFT"))));
    }

    @Test
    void traineeCannotSelfVerifyEmploymentOutcome() throws Exception {
        String dhanushToken = login("dhanush", "trainee123");
        String outcomesJson = mvc.perform(get("/api/employment/me").header("Authorization", dhanushToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long outcomeId = mapper.readTree(outcomesJson).path("data").get(0).path("id").asLong();

        mvc.perform(post("/api/verifications/outcome/" + outcomeId).header("Authorization", dhanushToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"source\":\"EMPLOYER_CONFIRMED\",\"evidenceType\":\"OFFER_LETTER\",\"submittedByStaff\":\"SpoofedHR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.source").value("SELF_REPORTED"))
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.verifiedByStaff").doesNotExist());
    }

    @Test
    void assignedTrainingStateTransitionsEnforced() throws Exception {
        String mgrToken = login("tcs_recruiter", "employer123");
        String dhanushToken = login("dhanush", "trainee123");

        String dhanushProfile = mvc.perform(get("/api/trainees/me").header("Authorization", dhanushToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long dhanushId = mapper.readTree(dhanushProfile).path("data").path("id").asLong();

        String projRes = mvc.perform(post("/api/staffing/projects").header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Training Guard Test\",\"teamSizeNeeded\":1}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long projId = mapper.readTree(projRes).path("data").path("id").asLong();

        String roleRes = mvc.perform(post("/api/staffing/projects/" + projId + "/roles").header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Cloud Engineer\",\"requiredSkills\":[\"Docker\"]}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long roleId = mapper.readTree(roleRes).path("data").path("id").asLong();

        String trRes = mvc.perform(post("/api/staffing/training").header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeId\":" + dhanushId + ",\"projectRoleId\":" + roleId + ",\"targetSkillName\":\"Docker\",\"rationale\":\"Required for container deployment\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long trainingId = mapper.readTree(trRes).path("data").path("id").asLong();

        // Manager cannot approve before employee submits evidence
        mvc.perform(post("/api/staffing/training/" + trainingId + "/review").header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"notes\":\"Premature approval\"}"))
                .andExpect(status().isBadRequest());

        // Employee cannot self-approve training status
        mvc.perform(post("/api/staffing/training/" + trainingId + "/submit").header("Authorization", dhanushToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"evidenceTitle\":\"Fake Cert\",\"status\":\"MANAGER_APPROVED\"}"))
                .andExpect(status().isForbidden());

        // Valid employee submission then manager approval succeeds
        mvc.perform(post("/api/staffing/training/" + trainingId + "/submit").header("Authorization", dhanushToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"evidenceTitle\":\"Docker Essentials Certificate\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("EVIDENCE_SUBMITTED"));

        mvc.perform(post("/api/staffing/training/" + trainingId + "/review").header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"notes\":\"Verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("MANAGER_APPROVED"));
    }

    @Test
    void adminResumeDryRunDoesNotOverwriteAdminProfileAndInstantGapIsSafe() throws Exception {
        String adminToken = login("admin", "admin123");

        // Dry-run resume parsing (persist=false) must not save a ResumeRecord for admin
        mvc.perform(multipart("/api/skills/extract-resume")
                        .param("resumeText", "Kavya Rao | kavya@example.com | Skills: Python, SQL, Docker, Power BI")
                        .param("persist", "false")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.extractedSkills").isArray());

        mvc.perform(get("/api/skills/my-resume").header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist());

        // Instant skill-gap deduplicates requiredSkills (capped at 100%) and handles nulls safely
        mvc.perform(post("/api/skill-gap/instant").header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"traineeSkills\":[\"SQL\"],\"requiredSkills\":[\"SQL\",\"sql\",\" SQL \"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matchPercentage").value(100.0));

        mvc.perform(post("/api/skill-gap/instant").header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matchPercentage").value(0.0));

        // Nested POST /api/courses/{id}/batches works without duplicating courseId in JSON body
        String coursesJson = mvc.perform(get("/api/courses").header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode firstCourse = mapper.readTree(coursesJson).path("data").get(0);
        long courseId = firstCourse.path("id").asLong();
        String batchCode = "BAT-TEST-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        mvc.perform(post("/api/courses/" + courseId + "/batches").header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"batchCode\":\"" + batchCode + "\",\"startDate\":\"2026-07-01\",\"endDate\":\"2026-09-01\",\"trainerName\":\"Prof. Test\",\"maxCapacity\":25}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.batchCode").value(batchCode));
    }

    @Test
    void round2GuardsBlockDomainSpoofingEmployerClaimsMeAndCaseDuplicates() throws Exception {
        String mgrToken = login("tcs_recruiter", "employer123");
        String dhanushToken = login("dhanush", "trainee123");

        // Employer/Manager blocked from trainee /api/claims/me workspace
        mvc.perform(get("/api/claims/me").header("Authorization", mgrToken))
                .andExpect(status().isForbidden());

        // Case-insensitive duplicate registration blocked
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String userLower = "case_" + suffix;
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + userLower + "\",\"email\":\"" + userLower + "@example.test\",\"password\":\"TestPass123!\",\"fullName\":\"Case One\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + userLower.toUpperCase() + "\",\"email\":\"other_" + suffix + "@example.test\",\"password\":\"TestPass123!\",\"fullName\":\"Case Two\"}"))
                .andExpect(status().isBadRequest());

        // Domain spoofing: unrelated issuerName with tcs.com email must downgrade to CLAIMANT_SUPPLIED
        String claimBody = mvc.perform(post("/api/claims/me").header("Authorization", dhanushToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"skillName\":\"TypeScript\",\"proficiency\":\"INTERMEDIATE\",\"visibility\":\"PRIVATE\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long claimId = mapper.readTree(claimBody).path("data").path("id").asLong();

        String spoofRes = mvc.perform(post("/api/claim-verifications/me").header("Authorization", dhanushToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subjectType\":\"SKILL_CLAIM\",\"subjectId\":" + claimId + ",\"issuerName\":\"Unrelated University\",\"issuerContactEmail\":\"hr@tcs.com\",\"contactProvenance\":\"ISSUER_DOMAIN_VERIFIED\",\"consentGiven\":true,\"visibilityChoice\":\"EMPLOYER_VISIBLE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contactProvenance").value("CLAIMANT_SUPPLIED"))
                .andReturn().getResponse().getContentAsString();
        long vrId = mapper.readTree(spoofRes).path("data").path("id").asLong();

        // Confirm once succeeds; re-confirming same status is rejected (no duplicate history spam)
        mvc.perform(put("/api/claim-verifications/" + vrId + "/review").header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"EMPLOYER_CONFIRMED\",\"reviewerNotes\":\"Confirmed\"}"))
                .andExpect(status().isOk());

        mvc.perform(put("/api/claim-verifications/" + vrId + "/review").header("Authorization", mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"EMPLOYER_CONFIRMED\",\"reviewerNotes\":\"Duplicate\"}"))
                .andExpect(status().isBadRequest());
    }
}