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
}
