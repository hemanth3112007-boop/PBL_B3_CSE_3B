package com.skillloop.skills;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class CompanyRoleIntelServiceTest {

    private CompanyRoleIntelService service;

    @BeforeEach
    void setUp() {
        JobRequirementRepository repo = Mockito.mock(JobRequirementRepository.class);
        when(repo.findByCompanyIgnoreCase(anyString())).thenReturn(List.of());
        service = new CompanyRoleIntelService(new AiSkillExtractionService(), repo);
    }

    @Test
    void wordBoundaryMatchingBlocksSubstringCollisionsLikeOswestryAndShortAcronyms() {
        List<String> sweTerms = service.expandRoleTerms("SWE");
        assertThat(service.scoreTitle("Mental Health Support Worker - Oswestry", "SWE", sweTerms)).isEqualTo(0);
        assertThat(service.scoreTitle("Facilities Maintenance Engineer", "SWE", sweTerms)).isLessThan(3);
        assertThat(service.scoreTitle("Senior Software Engineer, Distributed Systems", "SWE", sweTerms)).isGreaterThanOrEqualTo(5);

        assertThat(service.scoreTitle("Retail Training Coordinator", "AI", service.expandRoleTerms("AI"))).isEqualTo(0);
        assertThat(service.scoreTitle("Life Safety Specialist", "FE", service.expandRoleTerms("FE"))).isEqualTo(0);
        assertThat(service.scoreTitle("Warehouse Equipment Operator", "PM", service.expandRoleTerms("PM"))).isEqualTo(0);
    }

    @Test
    void slugResolutionMapsDeepMindAndBlocksCollidingAcronyms() {
        assertThat(service.buildCompanySlugs("Google Deepmind")).containsExactly("deepmind");
        assertThat(service.buildCompanySlugs("Cursor")).containsExactly("anysphere");
        assertThat(service.buildCompanySlugs("TCS")).isEmpty();
        assertThat(service.buildCompanySlugs("IBM")).isEmpty();
        assertThat(service.buildCompanySlugs("Infosys")).isEmpty();
        assertThat(service.buildCompanySlugs("Stripe")).containsExactly("stripe");
    }
}