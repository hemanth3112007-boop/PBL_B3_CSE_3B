package com.skillloop.skills;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class CompanyRoleIntelServiceTest {

    private JobRequirementRepository repo;
    private CompanyRoleIntelService service;

    @BeforeEach
    void setUp() {
        repo = Mockito.mock(JobRequirementRepository.class);
        when(repo.findByCompanyIgnoreCase(anyString())).thenReturn(List.of());
        when(repo.findAll()).thenReturn(List.of());
        service = new CompanyRoleIntelService(new AiSkillExtractionService(), repo);
    }

    @Test
    void wordBoundaryMatchingBlocksSubstringCollisionsLikeOswestry() {
        List<String> sweTerms = service.expandRoleTerms("SWE");
        assertThat(service.scoreTitle("Mental Health Support Worker - Oswestry", "SWE", sweTerms)).isEqualTo(0);
        assertThat(service.scoreTitle("Senior Software Engineer, Distributed Systems", "SWE", sweTerms)).isGreaterThanOrEqualTo(5);
        assertThat(service.scoreTitle("Retail Training Coordinator", "AI", service.expandRoleTerms("AI"))).isEqualTo(0);
        assertThat(service.scoreTitle("Life Safety Specialist", "FE", service.expandRoleTerms("FE"))).isEqualTo(0);
    }

    @Test
    void zeroApiTaxonomyResolvesArbitraryCompaniesAndHybridRolesLocally() {
        var tcsSwe = service.fetchCompanyRoleRequirements("TCS", "SWE");
        assertThat(tcsSwe.sourceType()).contains("LOCAL_TAXONOMY_ENGINE");
        assertThat(tcsSwe.requiredSkills()).contains("Java", "Python", "SQL");
        assertThat(tcsSwe.role()).isEqualTo("SWE");

        var deepmindMl = service.fetchCompanyRoleRequirements("Google Deepmind", "Senior ML Research Engineer");
        assertThat(deepmindMl.requiredSkills()).contains("Python", "Machine Learning", "MLOps");

        var rustBackend = service.fetchCompanyRoleRequirements("AnyStartup", "Senior Rust Backend Engineer");
        assertThat(rustBackend.requiredSkills()).contains("Rust", "System Design");

        var internFe = service.fetchCompanyRoleRequirements("Acme", "Junior Frontend React Intern");
        assertThat(internFe.requiredSkills()).contains("React", "TypeScript");
        assertThat(internFe.requiredSkills()).doesNotContain("System Design");
    }

    @Test
    void algorithmicCompanyMatchingMatchesAcronymsAndVariantsWithoutHardcoding() {
        assertThat(service.matchesCompanyAlgorithmically("TCS", "Tata Consultancy Services")).isTrue();
        assertThat(service.matchesCompanyAlgorithmically("Tata Consultancy Services Ltd.", "TCS")).isTrue();
        assertThat(service.matchesCompanyAlgorithmically("Google DeepMind", "DeepMind")).isTrue();
        assertThat(service.matchesCompanyAlgorithmically("IBM", "International Business Machines")).isTrue();
        assertThat(service.matchesCompanyAlgorithmically("TCS", "Total Care Services")).isTrue(); // same initials, still requires role title match
        assertThat(service.matchesCompanyAlgorithmically("Stripe", "Spotify")).isFalse();
    }

    @Test
    void localEmployerDatabaseTakesPriorityWhenCompanyAndRoleMatch() {
        JobRequirement jr = new JobRequirement();
        jr.setCompany("Tata Consultancy Services");
        jr.setJobTitle("Backend Java Software Engineer");
        jr.setRawJobDescription("Looking for Java, Spring Boot, PostgreSQL, and Docker experience.");
        when(repo.findAll()).thenReturn(List.of(jr));

        var res = service.fetchCompanyRoleRequirements("TCS", "SWE");
        assertThat(res.sourceType()).isEqualTo("EMPLOYER_DATABASE");
        assertThat(res.role()).isEqualTo("Backend Java Software Engineer");
        assertThat(res.requiredSkills()).contains("Java", "Spring Boot", "PostgreSQL", "Docker");
    }
}