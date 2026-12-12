package com.skillloop.audit;

import com.skillloop.auth.Role;
import com.skillloop.auth.User;
import com.skillloop.common.ApiResponse;
import com.skillloop.common.ResourceNotFoundException;
import com.skillloop.org.MembershipRepository;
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
@RequestMapping("/api/audit-events")
@Tag(name = "Audit Log", description = "Immutable audit trail for sensitive profile access and staffing decisions")
public class AuditController {

    private final AuditService auditService;
    private final MembershipRepository membershipRepository;
    private final TraineeRepository traineeRepository;

    public AuditController(
            AuditService auditService,
            MembershipRepository membershipRepository,
            TraineeRepository traineeRepository) {
        this.auditService = auditService;
        this.membershipRepository = membershipRepository;
        this.traineeRepository = traineeRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF', 'MANAGER', 'EMPLOYER')")
    @Operation(summary = "List recent audit events (tenant-scoped for employers/managers)")
    public ResponseEntity<ApiResponse<List<AuditEvent>>> getRecentEvents(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof User user
                && (user.getRole() == Role.EMPLOYER || user.getRole() == Role.MANAGER)) {
            Set<Long> orgIds = membershipRepository.findByUserIdAndActiveTrue(user.getId()).stream()
                    .map(m -> m.getOrganization().getId())
                    .collect(Collectors.toSet());
            Set<Long> orgEmployeeIds = orgIds.stream()
                    .flatMap(orgId -> traineeRepository.findByOrganizationIdAndActiveTrue(orgId).stream())
                    .map(Trainee::getId)
                    .collect(Collectors.toSet());
            return ResponseEntity.ok(ApiResponse.ok(auditService.getRecentEventsForScope(user.getId(), orgEmployeeIds)));
        }
        return ResponseEntity.ok(ApiResponse.ok(auditService.getRecentEvents()));
    }

    @GetMapping("/employee/{employeeId}")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF', 'MANAGER', 'EMPLOYER')")
    @Operation(summary = "List audit events for a specific employee (tenant-scoped for employers/managers)")
    public ResponseEntity<ApiResponse<List<AuditEvent>>> getEventsForEmployee(
            Authentication auth,
            @PathVariable Long employeeId) {
        if (auth != null && auth.getPrincipal() instanceof User user
                && (user.getRole() == Role.EMPLOYER || user.getRole() == Role.MANAGER)) {
            Trainee emp = traineeRepository.findById(employeeId)
                    .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
            Set<Long> orgIds = membershipRepository.findByUserIdAndActiveTrue(user.getId()).stream()
                    .map(m -> m.getOrganization().getId())
                    .collect(Collectors.toSet());
            if (emp.getOrganization() == null || !orgIds.contains(emp.getOrganization().getId())) {
                throw new AccessDeniedException("Access denied: employee belongs to another organization");
            }
        }
        return ResponseEntity.ok(ApiResponse.ok(auditService.getEventsForEmployee(employeeId)));
    }
}
