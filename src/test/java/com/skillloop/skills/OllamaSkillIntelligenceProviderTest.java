package com.skillloop.skills;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillloop.claims.ClaimEnums;
import com.skillloop.claims.SkillClaim;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class OllamaSkillIntelligenceProviderTest {

    private HttpServer server;
    private final AtomicReference<String> nextAssistantContent = new AtomicReference<>("{}");
    private final ObjectMapper mapper = new ObjectMapper();
    private GeminiSkillIntelligenceProvider geminiFallback;
    private OllamaSkillIntelligenceProvider provider;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/chat", exchange -> {
            byte[] respBytes = mapper.writeValueAsBytes(Map.of(
                    "message", Map.of("role", "assistant", "content", nextAssistantContent.get())
            ));
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, respBytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(respBytes);
            }
        });
        server.start();

        geminiFallback = Mockito.mock(GeminiSkillIntelligenceProvider.class);
        when(geminiFallback.parseRole(anyString())).thenReturn(
                new SkillIntelligenceProvider.RoleRequirements(
                        List.of("Python", "PostgreSQL"), List.of(), "INTERMEDIATE", 0, "heuristic-regex-v1", "1.0"
                ));

        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/api/chat";
        provider = new OllamaSkillIntelligenceProvider(geminiFallback, mapper, true, url, "skillloop", 10);
    }

    @AfterEach
    void tearDown() {
        if (server != null) server.stop(0);
    }

    @Test
    void extractFromResumeDropsHallucinatedClaimsNotInText() {
        nextAssistantContent.set("""
                {"claims":[
                  {"skill":"Airflow","evidence_quote":"Built Airflow DAGs","confidence":0.95},
                  {"skill":"Snowflake","evidence_quote":"load data into Snowflake","confidence":0.92},
                  {"skill":"Rust","evidence_quote":"invented quote not in resume","confidence":0.99}
                ]}
                """);

        var res = provider.extractFromResume("Priya N. - Built Airflow DAGs to load data into Snowflake.");
        assertThat(res.modelName()).isEqualTo("skillloop");
        assertThat(res.claims()).extracting(SkillIntelligenceProvider.ExtractedSkillFact::skill)
                .containsExactly("Airflow", "Snowflake");
    }

    @Test
    void parseRoleReturnsStructuredSkillsAndHonestEmptyArrays() {
        nextAssistantContent.set("""
                {"required":["Java","Go","PostgreSQL"],"preferred":["Redis"],"proficiency":"ADVANCED","experience_years":3}
                """);
        var res = provider.parseRole("Backend Engineer: 3+ years Java or Go, PostgreSQL. Nice to have: Redis.");
        assertThat(res.modelName()).isEqualTo("skillloop");
        assertThat(res.required()).containsExactly("Java", "Go", "PostgreSQL");
        assertThat(res.preferred()).containsExactly("Redis");
        assertThat(res.experienceYears()).isEqualTo(3);

        nextAssistantContent.set("""
                {"required":[],"preferred":[],"proficiency":"INTERMEDIATE","experience_years":0}
                """);
        var vague = provider.parseRole("Software developer role at Anthropic");
        assertThat(vague.required()).isEmpty();
        assertThat(vague.modelName()).isEqualTo("skillloop");
    }

    @Test
    void rankJobListingsParsesValidIndicesAndRejectsFalseMatches() {
        nextAssistantContent.set("""
                {"interpreted_intent":"Software Engineer","ranked_indices":[1,2,99],"rejected_reason":"Ignored Oswestry substring"}
                """);
        var ranked = provider.rankJobListings("Rolls-Royce", "SWE", List.of(
                "Facilities Technician - Oswestry",
                "Senior Software Engineer - Flight Controls",
                "Graduate Software Developer (Embedded C++)"
        ));
        assertThat(ranked).isPresent();
        assertThat(ranked.get().rankedIndices()).containsExactly(1, 2);
        assertThat(ranked.get().interpretedIntent()).isEqualTo("Software Engineer");
    }

    @Test
    void explainGapUsesFineTunedDiagnosisAndFallsBackWhenDisabled() {
        nextAssistantContent.set("""
                {"explanation":"Go is verified and HOT, whereas Kubernetes remains unverified and Kafka is dormant."}
                """);
        Skill goSkill = new Skill();
        goSkill.setName("Go");
        SkillClaim claim = new SkillClaim();
        claim.setSkill(goSkill);
        claim.setVerificationStatus(ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED);
        claim.setLastVerifiedAt(LocalDateTime.now().minusDays(10));

        var role = new SkillIntelligenceProvider.RoleRequirements(
                List.of("Go", "Kubernetes", "Kafka"), List.of(), "INTERMEDIATE", 0, "skillloop", "v1");
        var gap = provider.explainGap(List.of(claim), role);
        assertThat(gap.modelName()).isEqualTo("skillloop");
        assertThat(gap.explanation()).contains("HOT");

        OllamaSkillIntelligenceProvider disabled = new OllamaSkillIntelligenceProvider(
                geminiFallback, mapper, false, "http://127.0.0.1:1/api/chat", "skillloop", 5);
        var fb = disabled.parseRole("Seeking Python and PostgreSQL skills");
        assertThat(fb.modelName()).isEqualTo("heuristic-regex-v1");
        assertThat(fb.required()).contains("Python", "PostgreSQL");
    }
}