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
@RequestMapping("/api/claims")
@PreAuthorize("hasAnyRole('TRAINEE', 'ADMIN', 'INSTITUTE_STAFF')")
@Tag(name = "Skill Claims & Evidence", description = "Employee skill claims, corrections, evidence attachments, and explicit employer visibility submission")
public class ClaimController {

    private User requireUser(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof User u)) {
            throw new AccessDeniedException("Authentication required");
        }
        return u;
    }

    private final ClaimAndVerificationService claimService;

    public ClaimController(ClaimAndVerificationService claimService) {
        this.claimService = claimService;
    }

    @GetMapping("/me")
    @Operation(summary = "List all skill claims for the authenticated employee (resolved from JWT)")
    public ResponseEntity<ApiResponse<List<ClaimDtos.SkillClaimView>>> getMyClaims(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(claimService.getMyClaims(requireUser(auth))));
    }

    @PostMapping("/me")
    @Operation(summary = "Create or update a skill claim for the authenticated employee")
    public ResponseEntity<ApiResponse<ClaimDtos.SkillClaimView>> createOrUpdateClaim(
            Authentication auth,
            @Valid @RequestBody ClaimDtos.CreateClaimRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Skill claim saved", claimService.createOrUpdateClaim(requireUser(auth), request)));
    }

    @PutMapping("/me/{claimId}")
    @Operation(summary = "Correct or update an existing skill claim")
    public ResponseEntity<ApiResponse<ClaimDtos.SkillClaimView>> updateClaim(
            Authentication auth,
            @PathVariable Long claimId,
            @Valid @RequestBody ClaimDtos.UpdateClaimRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Skill claim updated", claimService.updateClaim(requireUser(auth), claimId, request)));
    }

    @PostMapping("/me/{claimId}/submit")
    @Operation(summary = "Explicitly submit a skill claim to the employer-visible profile")
    public ResponseEntity<ApiResponse<ClaimDtos.SkillClaimView>> submitToEmployer(
            Authentication auth,
            @PathVariable Long claimId) {
        return ResponseEntity.ok(ApiResponse.ok("Claim submitted to employer-visible profile", claimService.submitClaimToEmployer(requireUser(auth), claimId)));
    }

    @PostMapping("/me/{claimId}/withdraw")
    @Operation(summary = "Withdraw visibility of a skill claim (blocked if cited in a completed assignment)")
    public ResponseEntity<ApiResponse<ClaimDtos.SkillClaimView>> withdrawVisibility(
            Authentication auth,
            @PathVariable Long claimId) {
        return ResponseEntity.ok(ApiResponse.ok("Claim visibility withdrawn", claimService.withdrawClaimVisibility(requireUser(auth), claimId)));
    }

    @PostMapping("/me/evidence")
    @Operation(summary = "Attach evidence to a skill claim or employee profile")
    public ResponseEntity<ApiResponse<ClaimDtos.EvidenceView>> addEvidence(
            Authentication auth,
            @Valid @RequestBody ClaimDtos.CreateEvidenceRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Evidence attached", claimService.addEvidence(requireUser(auth), request)));
    }
}
