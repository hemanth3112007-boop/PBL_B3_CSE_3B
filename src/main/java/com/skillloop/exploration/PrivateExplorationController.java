package com.skillloop.exploration;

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

/**
 * Private employee career exploration workspace.
 * Strictly resolved from the authenticated user's JWT; never accepts an employeeId parameter.
 * Employer and Manager roles are explicitly denied access (403 Forbidden).
 */
@RestController
@RequestMapping("/api/private-exploration")
@PreAuthorize("hasRole('TRAINEE')")
@Tag(name = "Private Employee Exploration", description = "Private target roles and gap analyses invisible to employers")
public class PrivateExplorationController {

    private final PrivateExplorationService explorationService;

    public PrivateExplorationController(PrivateExplorationService explorationService) {
        this.explorationService = explorationService;
    }

    @GetMapping("/target-roles")
    @Operation(summary = "List the authenticated employee's private target roles")
    public ResponseEntity<ApiResponse<List<ExplorationDtos.TargetRoleView>>> getMyTargetRoles(Authentication auth) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(explorationService.getMyTargetRoles(user)));
    }

    @PostMapping("/target-roles")
    @Operation(summary = "Create a private target role for the authenticated employee")
    public ResponseEntity<ApiResponse<ExplorationDtos.TargetRoleView>> createTargetRole(
            Authentication auth,
            @Valid @RequestBody ExplorationDtos.CreateTargetRoleRequest request) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Private target role saved", explorationService.createTargetRole(user, request)));
    }

    @PostMapping("/analyze/{targetRoleId}")
    @Operation(summary = "Run employee-vs-role gap analysis for a private target role")
    public ResponseEntity<ApiResponse<ExplorationDtos.PrivateExplorationView>> analyzeTargetRole(
            Authentication auth,
            @PathVariable Long targetRoleId) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Private gap analysis completed", explorationService.analyzeTargetRole(user, targetRoleId)));
    }

    @GetMapping("/analyses")
    @Operation(summary = "List the authenticated employee's private gap analyses with staleness check")
    public ResponseEntity<ApiResponse<List<ExplorationDtos.PrivateExplorationView>>> getMyExplorations(Authentication auth) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(explorationService.getMyExplorations(user)));
    }
}
