package com.skillloop.staffing;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AssignedTrainingRepository extends JpaRepository<AssignedTraining, Long> {
    List<AssignedTraining> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
    List<AssignedTraining> findByProjectRoleIdOrderByCreatedAtDesc(Long projectRoleId);
    List<AssignedTraining> findAllByOrderByCreatedAtDesc();
}
