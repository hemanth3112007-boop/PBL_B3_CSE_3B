package com.skillloop.audit;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
    List<AuditEvent> findTop100ByOrderByTimestampDesc();
    List<AuditEvent> findTop100ByActorUserIdOrderByTimestampDesc(Long actorUserId);
    List<AuditEvent> findBySubjectEmployeeIdOrderByTimestampDesc(Long subjectEmployeeId);

    @Query("SELECT e FROM AuditEvent e WHERE e.actorUserId = :actorUserId OR e.subjectEmployeeId IN :employeeIds ORDER BY e.timestamp DESC")
    List<AuditEvent> findRecentForScope(
            @Param("actorUserId") Long actorUserId,
            @Param("employeeIds") Collection<Long> employeeIds,
            Pageable pageable);
}
