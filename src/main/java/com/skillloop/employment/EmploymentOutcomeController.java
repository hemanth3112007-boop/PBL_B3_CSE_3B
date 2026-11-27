package com.skillloop.employment;

import com.skillloop.auth.User;
import com.skillloop.common.ApiResponse;
import com.skillloop.config.OwnershipService;
import com.skillloop.training.Course;
import com.skillloop.training.CourseRepository;
import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employment")
@Tag(name = "Employment Outcomes", description = "Track trainee employment outcomes, job roles, salary bands, and retention")
public class EmploymentOutcomeController {

    private final EmploymentOutcomeService outcomeService;
    private final OwnershipService ownershipService;
    private final TraineeRepository traineeRepository;
    private final CourseRepository courseRepository;

    public EmploymentOutcomeController(
            EmploymentOutcomeService outcomeService,
            OwnershipService ownershipService,
            TraineeRepository traineeRepository,
            CourseRepository courseRepository) {
        this.outcomeService = outcomeService;
        this.ownershipService = ownershipService;
        this.traineeRepository = traineeRepository;
        this.courseRepository = courseRepository;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    @Operation(summary = "Get all employment outcomes, optionally filtered by status or course")
    public ResponseEntity<ApiResponse<List<EmploymentOutcome>>> getAllOutcomes(
            @RequestParam(required = false) EmploymentEnums.EmploymentStatus status,
            @RequestParam(required = false) Long courseId) {
        List<EmploymentOutcome> outcomes = outcomeService.getAllOutcomes(status, courseId);
        return ResponseEntity.ok(ApiResponse.ok(outcomes));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get employment outcome details by ID")
    public ResponseEntity<ApiResponse<EmploymentOutcome>> getOutcomeById(@PathVariable Long id, Authentication authentication) {
        EmploymentOutcome outcome = outcomeService.getOutcomeById(id);
        if (authentication != null && outcome.getTrainee() != null) {
            ownershipService.verifyTraineeOwnership(authentication, outcome.getTrainee().getId());
        }
        return ResponseEntity.ok(ApiResponse.ok(outcome));
    }

    @GetMapping("/trainee/{traineeId}")
    @Operation(summary = "Get employment history and outcomes for a specific trainee")
    public ResponseEntity<ApiResponse<List<EmploymentOutcome>>> getOutcomesByTrainee(@PathVariable Long traineeId, Authentication authentication) {
        if (authentication != null) {
            ownershipService.verifyTraineeOwnership(authentication, traineeId);
        }
        List<EmploymentOutcome> outcomes = outcomeService.getOutcomesByTrainee(traineeId);
        return ResponseEntity.ok(ApiResponse.ok(outcomes));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    @Operation(summary = "Record a new employment outcome for a trainee")
    public ResponseEntity<ApiResponse<EmploymentOutcome>> recordOutcome(@Valid @RequestBody EmploymentDtos.CreateEmploymentOutcomeRequest request) {
        EmploymentOutcome created = outcomeService.recordOutcome(request);
        return ResponseEntity.ok(ApiResponse.ok("Employment outcome recorded successfully", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    @Operation(summary = "Update an existing employment outcome")
    public ResponseEntity<ApiResponse<EmploymentOutcome>> updateOutcome(
            @PathVariable Long id,
            @RequestBody EmploymentDtos.UpdateEmploymentOutcomeRequest request) {
        EmploymentOutcome updated = outcomeService.updateOutcome(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Employment outcome updated successfully", updated));
    }

    @GetMapping("/me")
    @Operation(summary = "Get employment history and outcomes for the currently logged-in trainee")
    public ResponseEntity<ApiResponse<List<EmploymentOutcome>>> getMyOutcomes(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            return ResponseEntity.status(401).body(ApiResponse.error("Authentication required"));
        }
        Trainee trainee = traineeRepository.findByUserId(user.getId())
                .or(() -> traineeRepository.findByEmail(user.getEmail()))
                .orElse(null);
        if (trainee == null) {
            return ResponseEntity.ok(ApiResponse.ok(List.of()));
        }
        return ResponseEntity.ok(ApiResponse.ok(outcomeService.getOutcomesByTrainee(trainee.getId())));
    }

    @PostMapping("/me")
    @Operation(summary = "Submit an employment status update for the currently logged-in trainee")
    public ResponseEntity<ApiResponse<EmploymentOutcome>> recordMyOutcome(
            @RequestBody EmploymentDtos.CreateEmploymentOutcomeRequest request,
            Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            return ResponseEntity.status(401).body(ApiResponse.error("Authentication required"));
        }
        Trainee trainee = traineeRepository.findByUserId(user.getId())
                .or(() -> traineeRepository.findByEmail(user.getEmail()))
                .orElseThrow(() -> new IllegalArgumentException("No linked trainee profile found for user"));
        request.setTraineeId(trainee.getId());
        if (request.getCourseId() == null) {
            Course defaultCourse = courseRepository.findAll().stream().findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("No courses available"));
            request.setCourseId(defaultCourse.getId());
        }
        EmploymentOutcome created = outcomeService.recordOutcome(request);
        return ResponseEntity.ok(ApiResponse.ok("Employment status saved", created));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    @Operation(summary = "Delete an employment outcome record")
    public ResponseEntity<ApiResponse<Void>> deleteOutcome(@PathVariable Long id) {
        outcomeService.deleteOutcome(id);
        return ResponseEntity.ok(ApiResponse.ok("Outcome deleted successfully", null));
    }
}
