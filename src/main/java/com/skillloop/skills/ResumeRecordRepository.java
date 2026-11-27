package com.skillloop.skills;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ResumeRecordRepository extends JpaRepository<ResumeRecord, Long> {
    Optional<ResumeRecord> findByUserId(Long userId);
}
