package com.skillloop.analytics;

import com.skillloop.auth.Role;
import com.skillloop.auth.User;
import com.skillloop.claims.*;
import com.skillloop.common.ApiResponse;
import com.skillloop.org.MembershipRepository;
import com.skillloop.org.Organization;
import com.skillloop.org.OrganizationRepository;
import com.skillloop.staffing.*;
import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;
import java.util.stream.Collectors;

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
    private final MembershipRepository membershipRepository;
    private final TraineeRepository traineeRepository;

    public AnalyticsController(
            AnalyticsService analyticsService,
            OrganizationRepository organizationRepository,
            ProjectRepository projectRepository,
            ProjectRoleRepository projectRoleRepository,
            AssignedTrainingRepository assignedTrainingRepository,
            SkillClaimRepository skillClaimRepository,
            MembershipRepository membershipRepository,
            TraineeRepository traineeRepository) {
        this.analyticsService = analyticsService;
        this.organizationRepository = organizationRepository;
        this.projectRepository = projectRepository;
        this.projectRoleRepository = projectRoleRepository;
        this.assignedTrainingRepository = assignedTrainingRepository;
        this.skillClaimRepository = skillClaimRepository;
        this.membershipRepository = membershipRepository;
        this.traineeRepository = traineeRepository;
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
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF', 'MANAGER', 'EMPLOYER')")
    @Operation(summary = "Get explicitly scoped analytics with small-group suppression (< 5 suppressed)")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getScopedOverview(
            Authentication auth,
            @RequestParam(defaultValue = "INSTITUTE") String scope,
            @RequestParam(required = false) Long organizationId) {
        User caller = (auth != null && auth.getPrincipal() instanceof User u) ? u : null;
        boolean isEmployerOnly = caller != null && (caller.getRole() == Role.EMPLOYER || caller.getRole() == Role.MANAGER);
        if (isEmployerOnly && !"COMPANY".equalsIgnoreCase(scope)) {
            throw new AccessDeniedException("Employer/Manager roles can only access COMPANY-scoped analytics");
        }
        Set<Long> allowedOrgIds = isEmployerOnly
                ? membershipRepository.findByUserIdAndActiveTrue(caller.getId()).stream()
                    .map(m -> m.getOrganization().getId()).collect(Collectors.toSet())
                : null;
        if (allowedOrgIds != null && organizationId != null && !allowedOrgIds.contains(organizationId)) {
            throw new AccessDeniedException("Access denied: you do not belong to organization " + organizationId);
        }

        Organization org = organizationId != null
                ? organizationRepository.findById(organizationId).orElse(null)
                : organizationRepository.findAll().stream()
                    .filter(o -> o.getType().name().equalsIgnoreCase(scope))
                    .filter(o -> allowedOrgIds == null || allowedOrgIds.contains(o.getId()))
                    .findFirst().orElse(null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("scope", scope.toUpperCase());
        result.put("organizationId", org != null ? org.getId() : null);
        result.put("organizationName", org != null ? org.getName() : "All Organizations");
        result.put("smallGroupSuppressionThreshold", 5);

        if ("COMPANY".equalsIgnoreCase(scope)) {
            Set<Long> filterOrgIds = organizationId != null ? Set.of(organizationId) : allowedOrgIds;
            result.put("companyMetrics", buildCompanyStaffingMetrics(filterOrgIds));
        } else {
            AnalyticsDtos.OverviewMetrics overview = analyticsService.getOverviewMetrics();
            result.put("instituteMetrics", overview);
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
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'EMPLOYER')")
    @Operation(summary = "Company-scoped staffing analytics: unfilled project skills, training readiness impact, scarce skills")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCompanyStaffingMetrics(Authentication auth) {
        Set<Long> allowedOrgIds = null;
        if (auth != null && auth.getPrincipal() instanceof User caller
                && (caller.getRole() == Role.EMPLOYER || caller.getRole() == Role.MANAGER)) {
            allowedOrgIds = membershipRepository.findByUserIdAndActiveTrue(caller.getId()).stream()
                    .map(m -> m.getOrganization().getId()).collect(Collectors.toSet());
        }
        return ResponseEntity.ok(ApiResponse.ok(buildCompanyStaffingMetrics(allowedOrgIds)));
    }

    private Map<String, Object> buildCompanyStaffingMetrics(Set<Long> allowedOrgIds) {
        List<Project> projects = projectRepository.findAll().stream()
                .filter(p -> allowedOrgIds == null || (p.getOrganization() != null && allowedOrgIds.contains(p.getOrganization().getId())))
                .toList();
        Set<Long> projectIds = projects.stream().map(Project::getId).collect(Collectors.toSet());
        List<ProjectRole> roles = projectRoleRepository.findAll().stream()
                .filter(r -> allowedOrgIds == null || projectIds.contains(r.getProject().getId()))
                .toList();
        Set<Long> roleIds = roles.stream().map(ProjectRole::getId).collect(Collectors.toSet());
        List<AssignedTraining> trainings = assignedTrainingRepository.findAll().stream()
                .filter(t -> allowedOrgIds == null || roleIds.contains(t.getProjectRole().getId()))
                .toList();

        Map<String, Long> demandCount = new HashMap<>();
        for (ProjectRole r : roles) {
            r.getRequiredSkills().forEach(s -> demandCount.merge(s.getName(), 1L, Long::sum));
        }

        Set<Long> allowedEmployeeIds = allowedOrgIds == null ? null : allowedOrgIds.stream()
                .flatMap(orgId -> traineeRepository.findByOrganizationIdAndActiveTrue(orgId).stream())
                .map(Trainee::getId)
                .collect(Collectors.toSet());

        Map<String, Long> verifiedSupplyCount = new HashMap<>();
        for (SkillClaim c : skillClaimRepository.findAll()) {
            if (c.getVisibility() != ClaimEnums.VisibilityState.EMPLOYER_VISIBLE) continue;
            if (c.getVerificationStatus() != ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                    && c.getVerificationStatus() != ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED) continue;
            if (allowedEmployeeIds != null && !allowedEmployeeIds.contains(c.getEmployee().getId())) continue;
            verifiedSupplyCount.merge(c.getSkill().getName(), 1L, Long::sum);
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