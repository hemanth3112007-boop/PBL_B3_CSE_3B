package com.skillloop.skills;

import com.skillloop.auth.User;
import com.skillloop.common.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/learning-progress/me")
@PreAuthorize("hasAnyRole('TRAINEE', 'ADMIN', 'INSTITUTE_STAFF')")
public class LearningProgressController {
    private final LearningProgressRepository repository;

    public LearningProgressController(LearningProgressRepository repository) {
        this.repository = repository;
    }

    public record ProgressItem(String taskId, boolean completed, String status) {}

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProgressItem>>> get(Authentication authentication) {
        Long userId = userId(authentication);
        List<ProgressItem> items = repository.findByUserId(userId).stream()
                .map(p -> new ProgressItem(
                        p.getTaskId(),
                        p.isCompleted(),
                        p.getStatus() != null ? p.getStatus().name()
                                : (p.isCompleted() ? LearningProgress.ProgressStatus.COMPLETED.name()
                                : LearningProgress.ProgressStatus.NOT_STARTED.name())))
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(items));
    }

    @PutMapping("/{taskId}")
    public ResponseEntity<ApiResponse<ProgressItem>> put(@PathVariable String taskId,
                                                          @RequestBody ProgressItem request,
                                                          Authentication authentication) {
        if (taskId.isBlank() || taskId.length() > 100) {
            throw new IllegalArgumentException("Invalid task ID");
        }
        Long userId = userId(authentication);
        LearningProgress progress = repository.findByUserIdAndTaskId(userId, taskId)
                .orElseGet(LearningProgress::new);
        progress.setUserId(userId);
        progress.setTaskId(taskId);

        LearningProgress.ProgressStatus resolvedStatus;
        if (request.status() != null && !request.status().isBlank()) {
            try {
                resolvedStatus = LearningProgress.ProgressStatus.valueOf(request.status().trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Invalid progress status. Use NOT_STARTED, IN_PROGRESS, or COMPLETED.");
            }
        } else {
            resolvedStatus = request.completed()
                    ? LearningProgress.ProgressStatus.COMPLETED
                    : LearningProgress.ProgressStatus.NOT_STARTED;
        }

        progress.setStatus(resolvedStatus);
        progress.setCompleted(resolvedStatus == LearningProgress.ProgressStatus.COMPLETED);
        progress.setUpdatedAt(LocalDateTime.now());
        repository.save(progress);
        return ResponseEntity.ok(ApiResponse.ok(
                new ProgressItem(taskId, progress.isCompleted(), progress.getStatus().name())));
    }

    private Long userId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new IllegalArgumentException("Authentication required");
        }
        return user.getId();
    }
}
