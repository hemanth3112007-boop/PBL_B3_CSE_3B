package com.skillloop.staffing;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface StaffingComparisonRepository extends JpaRepository<StaffingComparison, Long> {
    Optional<StaffingComparison> findTopByProjectRoleIdOrderByLastRunAtDesc(Long projectRoleId);
}
