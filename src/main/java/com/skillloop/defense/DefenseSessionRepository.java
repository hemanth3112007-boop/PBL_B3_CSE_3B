package com.skillloop.defense;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DefenseSessionRepository extends JpaRepository<DefenseSession, Long> {
    List<DefenseSession> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);
}