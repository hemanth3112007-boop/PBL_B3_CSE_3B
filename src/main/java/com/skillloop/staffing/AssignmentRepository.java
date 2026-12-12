package com.skillloop.staffing;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    List<Assignment> findByProjectRoleIdOrderByDecidedAtDesc(Long projectRoleId);
    List<Assignment> findByEmployeeIdOrderByDecidedAtDesc(Long employeeId);
    List<Assignment> findAllByOrderByDecidedAtDesc();
    List<Assignment> findByDecisionAndReleasedAtIsNullAndSoftLockExpiresAtBefore(
            Assignment.Decision decision, LocalDateTime cutoff);
}