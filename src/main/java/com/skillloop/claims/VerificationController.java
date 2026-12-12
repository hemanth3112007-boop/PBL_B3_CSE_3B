package com.skillloop.claims;

import com.skillloop.auth.User;
import com.skillloop.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/claim-verifications")
@Tag(name = "Verification Pipeline", description = "Generalized verification requests with provenance, status history, and appeals")
public class VerificationController {

    private final ClaimAndVerificationService claimService;

    public VerificationController(ClaimAndVerificationService claimService) {
        this.claimService = claimService;
    }

    private User requireUser(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof User u)) {
            throw new AccessDeniedException("Authentication required");
        }
        return u;
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('TRAINEE', 'ADMIN', 'INSTITUTE_STAFF')")
    @Operation(summary = "List verification requests submitted by the authenticated employee")
    public ResponseEntity<ApiResponse<List<ClaimDtos.VerificationRequestView>>> getMyVerifications(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(claimService.getMyVerifications(requireUser(auth))));
    }

    @PostMapping("/me")
    @PreAuthorize("hasAnyRole('TRAINEE', 'ADMIN', 'INSTITUTE_STAFF')")
    @Operation(summary = "Submit a new verification request for a claim, certificate, employment, or project result")
    public ResponseEntity<ApiResponse<ClaimDtos.VerificationRequestView>> createVerification(
            Authentication auth,
            @Valid @RequestBody ClaimDtos.CreateVerificationRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Verification request submitted", claimService.createVerificationRequest(requireUser(auth), request)));
    }

    @PostMapping("/me/{requestId}/appeal")
    @PreAuthorize("hasAnyRole('TRAINEE', 'ADMIN', 'INSTITUTE_STAFF')")
    @Operation(summary = "Appeal a rejected, disputed, or expired verification request")
    public ResponseEntity<ApiResponse<ClaimDtos.VerificationRequestView>> appealVerification(
            Authentication auth,
            @PathVariable Long requestId,
            @Valid @RequestBody ClaimDtos.AppealRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Appeal recorded", claimService.appealVerification(requireUser(auth), requestId, request)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF', 'EMPLOYER', 'MANAGER')")
    @Operation(summary = "List verification requests for review (tenant-scoped for employers/managers)")
    public ResponseEntity<ApiResponse<List<ClaimDtos.VerificationRequestView>>> getAllVerifications(Authentication auth) {
        User caller = (auth != null && auth.getPrincipal() instanceof User u) ? u : null;
        return ResponseEntity.ok(ApiResponse.ok(claimService.getAllVerifications(caller)));
    }

    @PutMapping("/{requestId}/review")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF', 'EMPLOYER', 'MANAGER')")
    @Operation(summary = "Review and transition a verification request status (human-only, provenance-enforced)")
    public ResponseEntity<ApiResponse<ClaimDtos.VerificationRequestView>> reviewVerification(
            Authentication auth,
            @PathVariable Long requestId,
            @Valid @RequestBody ClaimDtos.ReviewVerificationRequest request) {
        User reviewer = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Verification status updated", claimService.reviewVerificationRequest(reviewer, requestId, request)));
    }
}
