package com.skillloop.staffing;

import com.skillloop.auth.User;
import com.skillloop.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staffing/bench")
@Tag(name = "Bench & Capacity Ledger", description = "Live bench roster, rolling roll-off horizons, 14-day expiring soft-locks, and systemic bench friction")
public class BenchController {

    private final BenchService benchService;

    public BenchController(BenchService benchService) {
        this.benchService = benchService;
    }

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Get live bench roster, capacity ledger, soft-locks, and systemic friction breakdown")
    public ResponseEntity<ApiResponse<BenchDtos.BenchOverviewView>> getOverview(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(benchService.getBenchOverview((User) auth.getPrincipal())));
    }

    @PostMapping("/soft-lock")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Create an auto-expiring soft-lock (max 14 days) on an employee's spare capacity")
    public ResponseEntity<ApiResponse<BenchDtos.SoftLockView>> createSoftLock(
            Authentication auth, @Valid @RequestBody BenchDtos.CreateSoftLockRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Soft-lock created",
                benchService.createSoftLock((User) auth.getPrincipal(), request)));
    }

    @PostMapping("/soft-locks/{assignmentId}/convert")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Convert an active, non-expired soft-lock into a confirmed ASSIGNED allocation")
    public ResponseEntity<ApiResponse<StaffingDtos.AssignmentView>> convertSoftLock(
            Authentication auth, @PathVariable Long assignmentId) {
        return ResponseEntity.ok(ApiResponse.ok("Soft-lock converted to confirmed assignment",
                benchService.convertSoftLockToAssigned((User) auth.getPrincipal(), assignmentId)));
    }

    @PostMapping("/allocations/{assignmentId}/release")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Release a soft-lock or roll off an active assignment early to restore bench capacity")
    public ResponseEntity<ApiResponse<StaffingDtos.AssignmentView>> releaseAllocation(
            Authentication auth, @PathVariable Long assignmentId,
            @RequestBody(required = false) BenchDtos.ReleaseAllocationRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Allocation released back to bench",
                benchService.releaseAllocation((User) auth.getPrincipal(), assignmentId,
                        request != null ? request.getReason() : null)));
    }

    @PostMapping("/soft-locks/sweep-expired")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Stamp expired soft-locks as released and return count swept")
    public ResponseEntity<ApiResponse<BenchDtos.SweepResultView>> sweepExpired(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok("Expired soft-locks swept",
                benchService.sweepExpiredSoftLocks((User) auth.getPrincipal())));
    }
}