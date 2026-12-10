package com.skillloop.claims;

import com.skillloop.auth.User;
import com.skillloop.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/claims")
@Tag(name = "Skill Claims & Evidence", description = "Employee skill claims, corrections, evidence attachments, and explicit employer visibility submission")
public class ClaimController {

    private final ClaimAndVerificationService claimService;

    public ClaimController(ClaimAndVerificationService claimService) {
        this.claimService = claimService;
    }

    @GetMapping("/me")
    @Operation(summary = "List all skill claims for the authenticated employee (resolved from JWT)")
    public ResponseEntity<ApiResponse<List<ClaimDtos.SkillClaimView>>> getMyClaims(Authentication auth) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(claimService.getMyClaims(user)));
    }

    @PostMapping("/me")
    @Operation(summary = "Create or update a skill claim for the authenticated employee")
    public ResponseEntity<ApiResponse<ClaimDtos.SkillClaimView>> createOrUpdateClaim(
            Authentication auth,
            @Valid @RequestBody ClaimDtos.CreateClaimRequest request) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Skill claim saved", claimService.createOrUpdateClaim(user, request)));
    }

    @PutMapping("/me/{claimId}")
    @Operation(summary = "Correct or update an existing skill claim")
    public ResponseEntity<ApiResponse<ClaimDtos.SkillClaimView>> updateClaim(
            Authentication auth,
            @PathVariable Long claimId,
            @Valid @RequestBody ClaimDtos.UpdateClaimRequest request) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Skill claim updated", claimService.updateClaim(user, claimId, request)));
    }

    @PostMapping("/me/{claimId}/submit")
    @Operation(summary = "Explicitly submit a skill claim to the employer-visible profile")
    public ResponseEntity<ApiResponse<ClaimDtos.SkillClaimView>> submitToEmployer(
            Authentication auth,
            @PathVariable Long claimId) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Claim submitted to employer-visible profile", claimService.submitClaimToEmployer(user, claimId)));
    }

    @PostMapping("/me/{claimId}/withdraw")
    @Operation(summary = "Withdraw visibility of a skill claim (blocked if cited in a completed assignment)")
    public ResponseEntity<ApiResponse<ClaimDtos.SkillClaimView>> withdrawVisibility(
            Authentication auth,
            @PathVariable Long claimId) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Claim visibility withdrawn", claimService.withdrawClaimVisibility(user, claimId)));
    }

    @PostMapping("/me/evidence")
    @Operation(summary = "Attach evidence to a skill claim or employee profile")
    public ResponseEntity<ApiResponse<ClaimDtos.EvidenceView>> addEvidence(
            Authentication auth,
            @Valid @RequestBody ClaimDtos.CreateEvidenceRequest request) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Evidence attached", claimService.addEvidence(user, request)));
    }
}
