package com.skillloop.org;

import com.skillloop.audit.AuditService;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employer/employees")
@PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
@Tag(name = "Employer Profile Projection", description = "Explicitly projected employer-visible employee records with audit logging")
public class EmployerProfileController {

    private final TraineeRepository traineeRepository;
    private final ClaimAndVerificationService claimService;
    private final CertificationRepository certificationRepository;
    private final AuditService auditService;

    public EmployerProfileController(
            TraineeRepository traineeRepository,
            ClaimAndVerificationService claimService,
            CertificationRepository certificationRepository,
            AuditService auditService) {
        this.traineeRepository = traineeRepository;
        this.claimService = claimService;
        this.certificationRepository = certificationRepository;
        this.auditService = auditService;
    }

    @GetMapping
    @Operation(summary = "List employer-visible employee profiles (explicit field projection, no private exploration)")
    public ResponseEntity<ApiResponse<List<EmployerVisibleProfileDto>>> listEmployees(
            @RequestParam(required = false) Long organizationId) {
        List<Trainee> employees = organizationId != null
                ? traineeRepository.findByOrganizationIdAndActiveTrue(organizationId)
                : traineeRepository.findByActiveTrue().stream().limit(25).toList();

        List<EmployerVisibleProfileDto> dtos = employees.stream()
                .map(this::toVisibleDto)
                .toList();

        auditService.log(null, "EmployerVisibleProfileList", organizationId, "VIEW_EMPLOYER_PROFILES",
                "Listed " + dtos.size() + " employer-visible profiles");
        return ResponseEntity.ok(ApiResponse.ok(dtos));
    }

    @GetMapping("/{employeeId}")
    @Operation(summary = "Get a single employer-visible employee profile (audited)")
    public ResponseEntity<ApiResponse<EmployerVisibleProfileDto>> getEmployee(@PathVariable Long employeeId) {
        Trainee employee = traineeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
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
