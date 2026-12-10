package com.skillloop.audit;

import com.skillloop.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/audit-events")
@Tag(name = "Audit Log", description = "Immutable audit trail for sensitive profile access and staffing decisions")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF', 'MANAGER', 'EMPLOYER')")
    @Operation(summary = "List recent audit events")
    public ResponseEntity<ApiResponse<List<AuditEvent>>> getRecentEvents() {
        return ResponseEntity.ok(ApiResponse.ok(auditService.getRecentEvents()));
    }

    @GetMapping("/employee/{employeeId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF', 'MANAGER', 'EMPLOYER')")
    @Operation(summary = "List audit events for a specific employee")
    public ResponseEntity<ApiResponse<List<AuditEvent>>> getEventsForEmployee(@PathVariable Long employeeId) {
        return ResponseEntity.ok(ApiResponse.ok(auditService.getEventsForEmployee(employeeId)));
    }
}
