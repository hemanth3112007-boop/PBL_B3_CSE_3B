package com.skillloop.claims;

import com.skillloop.auth.User;
import com.skillloop.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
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

    @GetMapping("/me")
    @Operation(summary = "List verification requests submitted by the authenticated employee")
    public ResponseEntity<ApiResponse<List<ClaimDtos.VerificationRequestView>>> getMyVerifications(Authentication auth) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(claimService.getMyVerifications(user)));
    }

    @PostMapping("/me")
    @Operation(summary = "Submit a new verification request for a claim, certificate, employment, or project result")
    public ResponseEntity<ApiResponse<ClaimDtos.VerificationRequestView>> createVerification(
            Authentication auth,
            @Valid @RequestBody ClaimDtos.CreateVerificationRequest request) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Verification request submitted", claimService.createVerificationRequest(user, request)));
    }

    @PostMapping("/me/{requestId}/appeal")
    @Operation(summary = "Appeal a rejected, disputed, or expired verification request")
    public ResponseEntity<ApiResponse<ClaimDtos.VerificationRequestView>> appealVerification(
            Authentication auth,
            @PathVariable Long requestId,
            @Valid @RequestBody ClaimDtos.AppealRequest request) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Appeal recorded", claimService.appealVerification(user, requestId, request)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF', 'EMPLOYER', 'MANAGER')")
    @Operation(summary = "List all verification requests for review")
    public ResponseEntity<ApiResponse<List<ClaimDtos.VerificationRequestView>>> getAllVerifications() {
        return ResponseEntity.ok(ApiResponse.ok(claimService.getAllVerifications()));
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
