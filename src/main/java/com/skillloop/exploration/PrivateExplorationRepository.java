package com.skillloop.exploration;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PrivateExplorationRepository extends JpaRepository<PrivateExploration, Long> {
    List<PrivateExploration> findByEmployeeIdOrderByLastRunAtDesc(Long employeeId);
}
