package com.skillloop.exploration;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TargetRoleRepository extends JpaRepository<TargetRole, Long> {
    List<TargetRole> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
}
