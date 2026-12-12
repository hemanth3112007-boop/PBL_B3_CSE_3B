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

import java.util.List;

@RestController
@RequestMapping("/api/staffing")
@Tag(name = "Employer Staffing & Projects", description = "Projects, project roles, decomposed candidate comparison, assigned training, and manager decisions")
public class StaffingController {

    private final StaffingService staffingService;

    public StaffingController(StaffingService staffingService) {
        this.staffingService = staffingService;
    }

    @GetMapping("/projects")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "List employer projects and their roles")
    public ResponseEntity<ApiResponse<List<StaffingDtos.ProjectView>>> listProjects(Authentication auth) {
        User caller = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(staffingService.listProjects(caller)));
    }

    @PostMapping("/projects")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Create a new employer project")
    public ResponseEntity<ApiResponse<StaffingDtos.ProjectView>> createProject(
            Authentication auth,
            @Valid @RequestBody StaffingDtos.CreateProjectRequest request) {
        User manager = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Project created", staffingService.createProject(manager, request)));
    }

    @PostMapping("/projects/{projectId}/roles")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Add a role requirement to a project")
    public ResponseEntity<ApiResponse<StaffingDtos.ProjectRoleView>> addRole(
            Authentication auth,
            @PathVariable Long projectId,
            @Valid @RequestBody StaffingDtos.CreateProjectRoleRequest request) {
        User caller = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Project role added", staffingService.addProjectRole(caller, projectId, request)));
    }

    @GetMapping("/roles/{projectRoleId}/compare")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Compare candidates against a project role using only employer-visible claims")
    public ResponseEntity<ApiResponse<StaffingDtos.StaffingComparisonView>> compareCandidates(
            Authentication auth,
            @PathVariable Long projectRoleId) {
        User caller = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(staffingService.compareCandidates(caller, projectRoleId)));
    }

    @PostMapping("/training")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Assign targeted training to an employee for a project role")
    public ResponseEntity<ApiResponse<StaffingDtos.AssignedTrainingView>> assignTraining(
            Authentication auth,
            @Valid @RequestBody StaffingDtos.AssignTrainingRequest request) {
        User manager = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Training assigned", staffingService.assignTraining(manager, request)));
    }

    @GetMapping("/training")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "List all assigned trainings")
    public ResponseEntity<ApiResponse<List<StaffingDtos.AssignedTrainingView>>> getAllTrainings(Authentication auth) {
        User caller = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(staffingService.getAllAssignedTrainings(caller)));
    }

    @GetMapping("/training/me")
    @PreAuthorize("hasAnyRole('TRAINEE', 'ADMIN')")
    @Operation(summary = "List assigned trainings for the authenticated employee")
    public ResponseEntity<ApiResponse<List<StaffingDtos.AssignedTrainingView>>> getMyTrainings(Authentication auth) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(staffingService.getMyAssignedTrainings(user)));
    }

    @PostMapping("/training/{trainingId}/submit")
    @PreAuthorize("hasAnyRole('TRAINEE', 'ADMIN')")
    @Operation(summary = "Employee submits completion evidence for assigned training")
    public ResponseEntity<ApiResponse<StaffingDtos.AssignedTrainingView>> submitTrainingEvidence(
            Authentication auth,
            @PathVariable Long trainingId,
            @Valid @RequestBody StaffingDtos.SubmitTrainingEvidenceRequest request) {
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Training evidence submitted", staffingService.submitTrainingEvidence(user, trainingId, request)));
    }

    @PostMapping("/training/{trainingId}/review")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Manager reviews submitted training evidence (approval updates employee eligibility)")
    public ResponseEntity<ApiResponse<StaffingDtos.AssignedTrainingView>> reviewTrainingEvidence(
            Authentication auth,
            @PathVariable Long trainingId,
            @Valid @RequestBody StaffingDtos.ReviewTrainingRequest request) {
        User manager = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Training evidence reviewed", staffingService.reviewTrainingEvidence(manager, trainingId, request)));
    }

    @PostMapping("/assignments")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Confirm a staffing assignment decision (audited)")
    public ResponseEntity<ApiResponse<StaffingDtos.AssignmentView>> decideAssignment(
            Authentication auth,
            @Valid @RequestBody StaffingDtos.CreateAssignmentRequest request) {
        User manager = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Assignment decision recorded", staffingService.decideAssignment(manager, request)));
    }

    @GetMapping("/assignments")
    @PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
    @Operation(summary = "List all staffing assignment decisions")
    public ResponseEntity<ApiResponse<List<StaffingDtos.AssignmentView>>> listAssignments(Authentication auth) {
        User caller = (User) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(staffingService.listAssignments(caller)));
    }
}
