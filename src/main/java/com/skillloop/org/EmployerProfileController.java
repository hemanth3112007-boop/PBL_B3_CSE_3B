package com.skillloop.org;

import com.skillloop.audit.AuditService;
import com.skillloop.auth.Role;
import com.skillloop.auth.User;
import com.skillloop.claims.ClaimAndVerificationService;
import com.skillloop.common.ApiResponse;
import com.skillloop.common.ResourceNotFoundException;
import com.skillloop.training.Certification;
import com.skillloop.training.CertificationRepository;
import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/employer/employees")
@PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
@Tag(name = "Employer Profile Projection", description = "Explicitly projected employer-visible employee records with audit logging")
public class EmployerProfileController {

    private final TraineeRepository traineeRepository;
    private final ClaimAndVerificationService claimService;
    private final CertificationRepository certificationRepository;
    private final MembershipRepository membershipRepository;
    private final AuditService auditService;

    public EmployerProfileController(
            TraineeRepository traineeRepository,
            ClaimAndVerificationService claimService,
            CertificationRepository certificationRepository,
            MembershipRepository membershipRepository,
            AuditService auditService) {
        this.traineeRepository = traineeRepository;
        this.claimService = claimService;
        this.certificationRepository = certificationRepository;
        this.membershipRepository = membershipRepository;
        this.auditService = auditService;
    }

    private Set<Long> resolveCallerOrgIds(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof User user)) {
            throw new AccessDeniedException("Authentication required");
        }
        if (user.getRole() == Role.ADMIN) {
            return null;
        }
        return membershipRepository.findByUserIdAndActiveTrue(user.getId()).stream()
                .map(m -> m.getOrganization().getId())
                .collect(Collectors.toSet());
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "List employer-visible employee profiles (explicit field projection, tenant-scoped)")
    public ResponseEntity<ApiResponse<List<EmployerVisibleProfileDto>>> listEmployees(
            Authentication auth,
            @RequestParam(required = false) Long organizationId) {
        Set<Long> allowedOrgIds = resolveCallerOrgIds(auth);
        List<Trainee> employees;
        if (organizationId != null) {
            if (allowedOrgIds != null && !allowedOrgIds.contains(organizationId)) {
                throw new AccessDeniedException("Access denied: you do not belong to organization " + organizationId);
            }
            employees = traineeRepository.findByOrganizationIdAndActiveTrue(organizationId);
        } else if (allowedOrgIds != null) {
            employees = allowedOrgIds.stream()
                    .flatMap(orgId -> traineeRepository.findByOrganizationIdAndActiveTrue(orgId).stream())
                    .toList();
        } else {
            employees = traineeRepository.findByActiveTrue().stream().limit(25).toList();
        }

        List<EmployerVisibleProfileDto> dtos = employees.stream()
                .map(this::toVisibleDto)
                .toList();

        auditService.log(null, "EmployerVisibleProfileList", organizationId, "VIEW_EMPLOYER_PROFILES",
                "Listed " + dtos.size() + " employer-visible profiles");
        return ResponseEntity.ok(ApiResponse.ok(dtos));
    }

    @GetMapping("/{employeeId}")
    @Transactional(readOnly = true)
    @Operation(summary = "Get a single employer-visible employee profile (audited, tenant-scoped)")
    public ResponseEntity<ApiResponse<EmployerVisibleProfileDto>> getEmployee(
            Authentication auth,
            @PathVariable Long employeeId) {
        Set<Long> allowedOrgIds = resolveCallerOrgIds(auth);
        Trainee employee = traineeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        if (allowedOrgIds != null && (employee.getOrganization() == null || !allowedOrgIds.contains(employee.getOrganization().getId()))) {
            throw new AccessDeniedException("Access denied: employee belongs to another organization");
        }
        auditService.log(employee.getId(), "EmployerVisibleProfile", employee.getId(), "VIEW_EMPLOYEE_PROFILE",
                "Viewed employer-visible profile for employee " + employee.getId());
        return ResponseEntity.ok(ApiResponse.ok(toVisibleDto(employee)));
    }

    private EmployerVisibleProfileDto toVisibleDto(Trainee emp) {
        List<EmployerVisibleProfileDto.VisibleCertificateDto> certs = certificationRepository.findByEnrollmentTraineeId(emp.getId())
                .stream()
                .filter(c -> c.getStatus() == Certification.Status.ACTIVE)
                .map(c -> new EmployerVisibleProfileDto.VisibleCertificateDto(
                        c.getCertificateNumber(),
                        c.getEnrollment() != null && c.getEnrollment().getBatch() != null && c.getEnrollment().getBatch().getCourse() != null
                                ? c.getEnrollment().getBatch().getCourse().getTitle()
                                : "Course",
                        c.getVerifyingAuthority(),
                        c.getIssueDate(),
                        c.getStatus().name()
                ))
                .toList();

        return new EmployerVisibleProfileDto(
                emp.getId(),
                emp.getFirstName(),
                emp.getLastName(),
                emp.getDepartment(),
                emp.getCurrentRole(),
                emp.getAvailabilityStatus(),
                emp.getAvailabilityPercent(),
                emp.getEmploymentStartDate(),
                emp.isDemoData(),
                claimService.getEmployerVisibleClaims(emp.getId()),
                certs
        );
    }
}
