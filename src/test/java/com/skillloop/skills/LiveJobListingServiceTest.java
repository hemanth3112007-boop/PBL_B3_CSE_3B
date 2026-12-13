package com.skillloop.skills;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

class LiveJobListingServiceTest {

    private JobRequirementRepository repo;
    private LiveJobListingService service;

    @BeforeEach
    void setUp() {
        repo = Mockito.mock(JobRequirementRepository.class);
        when(repo.findByActiveTrue()).thenReturn(List.of());
        service = new LiveJobListingService(new AiSkillExtractionService(), repo, new ObjectMapper());
    }

    @Test
    void strictCompanyMatchingPreventsOswestryStyleCollisions() {
        assertThat(service.matchesCompanyNameStrictly("Anthropic", "Anthropic")).isTrue();
        assertThat(service.matchesCompanyNameStrictly("Anthropic", "Anthropic PBC")).isTrue();
        assertThat(service.matchesCompanyNameStrictly("Stripe", "Stripe, Inc.")).isTrue();
        assertThat(service.matchesCompanyNameStrictly("Google DeepMind", "DeepMind")).isTrue();
        assertThat(service.matchesCompanyNameStrictly("TCS", "Total Care Services")).isFalse();
        assertThat(service.matchesCompanyNameStrictly("OpenAI", "OpenTable")).isFalse();
    }

    @Test
    void roleExpansionAndWordBoundaryRankingAvoidsSubstringFalsePositives() {
        List<String> sdeTerms = service.expandRoleTerms("SDE");
        assertThat(service.scoreTitle("Software Engineer, Distributed Systems", "SDE", sdeTerms)).isGreaterThanOrEqualTo(6);
        assertThat(service.scoreTitle("Mental Health Support Worker - Oswestry", "SWE", service.expandRoleTerms("SWE"))).isEqualTo(0);
        assertThat(service.scoreTitle("Recruiting Coordinator", "AI", service.expandRoleTerms("AI"))).isEqualTo(0);
    }

    @Test
    void cleansDoubleEncodedGreenhouseHtmlIntoReadablePlainText() {
        String raw = "&lt;p&gt;Build &lt;strong&gt;Python&lt;/strong&gt; &amp;amp; Rust services.&lt;/p&gt;&lt;ul&gt;&lt;li&gt;PostgreSQL&lt;/li&gt;&lt;/ul&gt;";
        String plain = service.cleanHtmlToPlainText(raw);
        assertThat(plain).contains("Python & Rust services");
        assertThat(plain).contains("- PostgreSQL");
        assertThat(plain).doesNotContain("<p>", "&lt;");
    }

    @Test
    void directUrlValidatorBlocksSsrfAndUnsafeSchemes() {
        for (String bad : List.of(
                "javascript:alert(1)",
                "file:///etc/passwd",
                "http://localhost:8080/api/auth/me",
                "https://127.0.0.1/internal",
                "https://169.254.169.254/latest/meta-data/",
                "https://100.64.0.1/internal",
                "https://[fd00::1]/internal")) {
            assertThatThrownBy(() -> service.validateSafePublicUrl(bad))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void employerDatabaseMatchesOfflineWithoutTouchingNetwork() {
        JobRequirement jr = new JobRequirement();
        jr.setId(99L);
        jr.setCompany("TCS");
        jr.setJobTitle("Junior Data Analyst");
        jr.setRawJobDescription("Seeking SQL, Python, Power BI, and Excel skills.");
        when(repo.findByActiveTrue()).thenReturn(List.of(jr));

        var res = service.searchLiveJobs("TCS", "Data Analyst", null);
        assertThat(res.found()).isTrue();
        assertThat(res.source()).isEqualTo("EMPLOYER_DATABASE");
        assertThat(res.listings()).hasSize(1);
        assertThat(res.listings().get(0).extractedSkills()).contains("SQL", "Python", "Power BI");
    }

    @Test
    void workdayDirectoryResolvesEnterpriseBoardsAndCommonTypos() {
        var rr1 = service.resolveWorkdayBoard("Rolls-Royce");
        var rr2 = service.resolveWorkdayBoard("Roll Royce");
        var nv = service.resolveWorkdayBoard("NVIDIA");
        assertThat(rr1).isNotNull();
        assertThat(rr1.tenant()).isEqualTo("rollsroyce");
        assertThat(rr2).isEqualTo(rr1);
        assertThat(nv).isNotNull();
        assertThat(nv.site()).isEqualTo("NVIDIAExternalCareerSite");
    }
}