package com.skillloop.analytics;

import com.skillloop.common.ApiResponse;
import com.skillloop.org.Organization;
import com.skillloop.org.OrganizationRepository;
import com.skillloop.staffing.*;
import com.skillloop.claims.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;

@RestController
@RequestMapping("/api/analytics")
@Tag(name = "Analytics & Reports", description = "Aggregated outcome statistics, longitudinal retention, course rankings, and skill-gap metrics for Recharts dashboards")
@PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final OrganizationRepository organizationRepository;
    private final ProjectRepository projectRepository;
    private final ProjectRoleRepository projectRoleRepository;
    private final AssignedTrainingRepository assignedTrainingRepository;
    private final SkillClaimRepository skillClaimRepository;

    public AnalyticsController(
            AnalyticsService analyticsService,
            OrganizationRepository organizationRepository,
            ProjectRepository projectRepository,
            ProjectRoleRepository projectRoleRepository,
            AssignedTrainingRepository assignedTrainingRepository,
            SkillClaimRepository skillClaimRepository) {
        this.analyticsService = analyticsService;
        this.organizationRepository = organizationRepository;
        this.projectRepository = projectRepository;
        this.projectRoleRepository = projectRoleRepository;
        this.assignedTrainingRepository = assignedTrainingRepository;
        this.skillClaimRepository = skillClaimRepository;
    }

    @GetMapping("/overview")
    @Operation(summary = "Get high-level summary KPIs (Total trainees, completed, employed, employment rate, verification rate)")
    public ResponseEntity<ApiResponse<AnalyticsDtos.OverviewMetrics>> getOverview() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getOverviewMetrics()));
    }

    @GetMapping("/longitudinal")
    @Operation(summary = "Get longitudinal tracking metrics at 3, 6, and 12 month retention intervals")
    public ResponseEntity<ApiResponse<List<AnalyticsDtos.LongitudinalMilestoneMetric>>> getLongitudinal() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getLongitudinalMetrics()));
    }

    @GetMapping("/salary-bands")
    @Operation(summary = "Get distribution of trainee monthly salaries across standardized salary bands")
    public ResponseEntity<ApiResponse<List<AnalyticsDtos.SalaryBandMetric>>> getSalaryBands() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getSalaryBandDistribution()));
    }

    @GetMapping("/course-performance")
    @Operation(summary = "Compare employment outcomes, retention, training relevance and skill match across all courses")
    public ResponseEntity<ApiResponse<List<AnalyticsDtos.CoursePerformanceMetric>>> getCoursePerformance() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getCoursePerformance()));
    }

    @GetMapping("/skill-gap-summary")
    @Operation(summary = "Identify top demanded skills across employers and highlight curriculum gaps")
    public ResponseEntity<ApiResponse<List<AnalyticsDtos.SkillFrequencyMetric>>> getSkillGapSummary() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getSkillGapSummary()));
    }

    @GetMapping("/districts")
    @Operation(summary = "Compare trainee employment rates across administrative districts")
    public ResponseEntity<ApiResponse<List<AnalyticsDtos.DistrictOutcomeMetric>>> getDistricts() {
        return ResponseEntity.ok(ApiResponse.ok(analyticsService.getDistrictMetrics()));
    }

    @GetMapping("/scoped-overview")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF', 'MANAGER', 'EMPLOYER')")
    @Operation(summary = "Get explicitly scoped analytics with small-group suppression (< 5 suppressed)")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getScopedOverview(
            @RequestParam(defaultValue = "INSTITUTE") String scope,
            @RequestParam(required = false) Long organizationId) {
        Organization org = organizationId != null
                ? organizationRepository.findById(organizationId).orElse(null)
                : organizationRepository.findAll().stream()
                    .filter(o -> o.getType().name().equalsIgnoreCase(scope))
                    .findFirst().orElse(null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("scope", scope.toUpperCase());
        result.put("organizationId", org != null ? org.getId() : null);
        result.put("organizationName", org != null ? org.getName() : "All Organizations");
        result.put("smallGroupSuppressionThreshold", 5);

        if ("COMPANY".equalsIgnoreCase(scope)) {
            result.put("companyMetrics", buildCompanyStaffingMetrics());
        } else {
            AnalyticsDtos.OverviewMetrics overview = analyticsService.getOverviewMetrics();
            result.put("instituteMetrics", overview);
            // Suppress small district cells (< 5 trainees) to protect individual privacy
            List<Map<String, Object>> safeDistricts = analyticsService.getDistrictMetrics().stream()
                    .map(d -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("district", d.getDistrict());
                        boolean suppressed = d.getTotalTrainees() < 5;
                        m.put("suppressed", suppressed);
                        m.put("totalTrainees", suppressed ? null : d.getTotalTrainees());
                        m.put("employedCount", suppressed ? null : d.getEmployedCount());
                        m.put("employmentRate", suppressed ? null : d.getEmploymentRate());
                        return m;
                    })
                    .toList();
            result.put("districts", safeDistricts);
        }
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/company-staffing")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'EMPLOYER')")
    @Operation(summary = "Company-scoped staffing analytics: unfilled project skills, training readiness impact, scarce skills")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCompanyStaffingMetrics() {
        return ResponseEntity.ok(ApiResponse.ok(buildCompanyStaffingMetrics()));
    }

    private Map<String, Object> buildCompanyStaffingMetrics() {
        List<Project> projects = projectRepository.findAll();
        List<ProjectRole> roles = projectRoleRepository.findAll();
        List<AssignedTraining> trainings = assignedTrainingRepository.findAll();

        Map<String, Long> demandCount = new HashMap<>();
        for (ProjectRole r : roles) {
            r.getRequiredSkills().forEach(s -> demandCount.merge(s.getName(), 1L, Long::sum));
        }

        Map<String, Long> verifiedSupplyCount = new HashMap<>();
        for (SkillClaim c : skillClaimRepository.findAll()) {
            if (c.getVisibility() == ClaimEnums.VisibilityState.EMPLOYER_VISIBLE
                    && (c.getVerificationStatus() == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                    || c.getVerificationStatus() == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED)) {
                verifiedSupplyCount.merge(c.getSkill().getName(), 1L, Long::sum);
            }
        }

        List<String> unfilledSkills = demandCount.keySet().stream()
                .filter(sk -> verifiedSupplyCount.getOrDefault(sk, 0L) == 0L)
                .sorted()
                .toList();

        List<String> scarceSkills = demandCount.entrySet().stream()
                .filter(e -> verifiedSupplyCount.getOrDefault(e.getKey(), 0L) <= e.getValue())
                .map(Map.Entry::getKey)
                .sorted()
                .toList();

        long approvedTrainings = trainings.stream()
                .filter(t -> t.getStatus() == AssignedTraining.TrainingStatus.MANAGER_APPROVED)
                .count();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("scope", "COMPANY");
        m.put("totalProjects", projects.size());
        m.put("totalProjectRoles", roles.size());
        m.put("unfilledProjectSkills", unfilledSkills);
        m.put("scarceSkillsAcrossTeams", scarceSkills);
        m.put("assignedTrainingsCount", trainings.size());
        m.put("approvedTrainingsCount", approvedTrainings);
        return m;
    }
}

