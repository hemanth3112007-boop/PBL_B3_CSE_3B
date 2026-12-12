package com.skillloop.defense;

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
 * Private employee Defense-of-Work Comprehension Gate.
 * Strictly JWT-scoped to TRAINEE; employers and HR receive 403 Forbidden.
 * Failed drills stay private; only explicit promotion of a PASSED run creates employer-visible evidence.
 */
@RestController
@RequestMapping("/api/private-defense")
@PreAuthorize("hasRole('TRAINEE')")
@Tag(name = "Private Defense-of-Work Gate", description = "Private adversarial fault-injection checks proving human comprehension under AI-assisted coding")
public class DefenseGateController {

    private final DefenseGateService defenseGateService;

    public DefenseGateController(DefenseGateService defenseGateService) {
        this.defenseGateService = defenseGateService;
    }

    @GetMapping("/sessions")
    @Operation(summary = "List the authenticated employee's private Defense-of-Work sessions")
    public ResponseEntity<ApiResponse<List<DefenseDtos.DefenseSessionView>>> listMySessions(Authentication auth) {
        return ResponseEntity.ok(ApiResponse.ok(defenseGateService.listMySessions((User) auth.getPrincipal())));
    }

    @PostMapping("/sessions")
    @Operation(summary = "Start a private Defense-of-Work fault-injection session for an artifact")
    public ResponseEntity<ApiResponse<DefenseDtos.DefenseSessionView>> startSession(
            Authentication auth, @Valid @RequestBody DefenseDtos.StartDefenseRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Defense-of-Work session generated",
                defenseGateService.startSession((User) auth.getPrincipal(), request)));
    }

    @PostMapping("/sessions/{sessionId}/submit")
    @Operation(summary = "Submit defense explanations for private Socratic evaluation (never visible to employers)")
    public ResponseEntity<ApiResponse<DefenseDtos.DefenseSessionView>> submitAnswers(
            Authentication auth, @PathVariable Long sessionId,
            @Valid @RequestBody DefenseDtos.SubmitAnswersRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Defense answers evaluated privately",
                defenseGateService.submitAnswers((User) auth.getPrincipal(), sessionId, request)));
    }

    @PostMapping("/sessions/{sessionId}/promote")
    @Operation(summary = "Explicitly promote a PASSED defense transcript into employer-visible ASSESSMENT evidence (does not auto-verify)")
    public ResponseEntity<ApiResponse<DefenseDtos.DefenseSessionView>> promoteSession(
            Authentication auth, @PathVariable Long sessionId) {
        return ResponseEntity.ok(ApiResponse.ok("Defense proof promoted to employer-visible evidence",
                defenseGateService.promotePassedSession((User) auth.getPrincipal(), sessionId)));
    }
}