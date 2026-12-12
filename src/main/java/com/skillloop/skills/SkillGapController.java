package com.skillloop.skills;

import com.skillloop.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/skill-gap")
@Tag(name = "Skill-Gap Analysis", description = "Compare course syllabi against employer requirements and generate AI explanations")
@PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
public class SkillGapController {

    private final SkillGapAnalysisService analysisService;

    public SkillGapController(SkillGapAnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @GetMapping
    @Operation(summary = "Get all completed skill-gap analysis results")
    public ResponseEntity<ApiResponse<List<SkillGapAnalysisResult>>> getAllResults() {
        return ResponseEntity.ok(ApiResponse.ok(analysisService.getAllResults()));
    }

    @GetMapping("/course/{courseId}")
    @Operation(summary = "Get skill-gap analysis results for a specific course")
    public ResponseEntity<ApiResponse<List<SkillGapAnalysisResult>>> getByCourse(@PathVariable Long courseId) {
        return ResponseEntity.ok(ApiResponse.ok(analysisService.getResultsByCourse(courseId)));
    }

    @PostMapping("/analyze/course/{courseId}/job/{jobId}")
    @Operation(summary = "Run AI skill-gap diagnosis between a course and a specific employer job requirement")
    public ResponseEntity<ApiResponse<SkillGapAnalysisResult>> analyzeCourseAndJob(
            @PathVariable Long courseId,
            @PathVariable Long jobId) {
        SkillGapAnalysisResult result = analysisService.analyzeCourseAgainstJob(courseId, jobId);
        return ResponseEntity.ok(ApiResponse.ok("Skill-gap analysis completed", result));
    }

    @PostMapping("/analyze/course/{courseId}/all-jobs")
    @Operation(summary = "Run AI skill-gap diagnosis comparing a course against ALL active employer job postings")
    public ResponseEntity<ApiResponse<List<SkillGapAnalysisResult>>> analyzeAgainstAllJobs(@PathVariable Long courseId) {
        List<SkillGapAnalysisResult> results = analysisService.analyzeCourseAgainstAllJobs(courseId);
        return ResponseEntity.ok(ApiResponse.ok("Comprehensive skill-gap analysis completed", results));
    }

    // ── Instant array-based gap analysis (used by frontend JD Matcher) ──────────
    public record InstantGapRequest(List<String> traineeSkills, List<String> requiredSkills) {}

    @PostMapping("/instant")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Instant skill-gap analysis from two skill arrays (no DB entities needed)")
    public ResponseEntity<ApiResponse<SkillDtos.InstantGapResponse>> instantGapAnalysis(
            @RequestBody InstantGapRequest request) {

        List<String> safeTrainee = request != null && request.traineeSkills() != null ? request.traineeSkills() : List.of();
        List<String> safeRequired = request != null && request.requiredSkills() != null ? request.requiredSkills() : List.of();

        Set<String> traineeSet = safeTrainee.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(s -> s.trim().toLowerCase())
                .collect(Collectors.toSet());

        java.util.Map<String, String> uniqueRequired = new java.util.LinkedHashMap<>();
        for (String s : safeRequired) {
            if (s != null && !s.isBlank()) {
                uniqueRequired.putIfAbsent(s.trim().toLowerCase(), s.trim());
            }
        }

        List<String> matched = uniqueRequired.entrySet().stream()
                .filter(e -> traineeSet.contains(e.getKey()))
                .map(java.util.Map.Entry::getValue)
                .collect(Collectors.toList());

        List<String> missing = uniqueRequired.entrySet().stream()
                .filter(e -> !traineeSet.contains(e.getKey()))
                .map(java.util.Map.Entry::getValue)
                .collect(Collectors.toList());

        double matchPct = uniqueRequired.isEmpty() ? 0.0
                : Math.round((matched.size() * 100.0 / uniqueRequired.size()) * 10.0) / 10.0;

        String level = matchPct >= 80 ? "HIGH_MATCH" : matchPct >= 50 ? "MODERATE_MATCH" : "CRITICAL_GAP";

        String explanation = String.format(
                "Trainee matches %.1f%% of required skills. Matched: %s. Missing: %s.",
                matchPct,
                matched.isEmpty() ? "none" : String.join(", ", matched),
                missing.isEmpty() ? "none" : String.join(", ", missing));

        SkillDtos.InstantGapResponse resp = new SkillDtos.InstantGapResponse(
                matchPct,
                String.join(", ", matched),
                String.join(", ", missing),
                level,
                explanation,
                java.time.Instant.now().toString());

        return ResponseEntity.ok(ApiResponse.ok(resp));
    }
}

