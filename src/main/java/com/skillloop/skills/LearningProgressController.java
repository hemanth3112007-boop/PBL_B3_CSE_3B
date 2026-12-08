package com.skillloop.skills;

import com.skillloop.auth.User;
import com.skillloop.common.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/learning-progress/me")
public class LearningProgressController {
    private final LearningProgressRepository repository;

    public LearningProgressController(LearningProgressRepository repository) {
        this.repository = repository;
    }

    public record ProgressItem(String taskId, boolean completed) {}

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProgressItem>>> get(Authentication authentication) {
        Long userId = userId(authentication);
        List<ProgressItem> items = repository.findByUserId(userId).stream()
                .map(p -> new ProgressItem(p.getTaskId(), p.isCompleted())).toList();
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
        progress.setCompleted(request.completed());
        progress.setUpdatedAt(LocalDateTime.now());
        repository.save(progress);
        return ResponseEntity.ok(ApiResponse.ok(new ProgressItem(taskId, progress.isCompleted())));
    }

    private Long userId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new IllegalArgumentException("Authentication required");
        }
        return user.getId();
    }
}
