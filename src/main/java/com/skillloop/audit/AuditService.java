package com.skillloop.audit;

import com.skillloop.auth.User;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditService {

    private final AuditEventRepository auditEventRepository;

    public AuditService(AuditEventRepository auditEventRepository) {
        this.auditEventRepository = auditEventRepository;
    }

    public void log(Long subjectEmployeeId, String resourceType, Long resourceId, String action, String details) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long actorId = null;
        String actorUsername = "system";
        String actorRole = "SYSTEM";
        if (auth != null && auth.getPrincipal() instanceof User user) {
            actorId = user.getId();
            actorUsername = user.getUsername();
            actorRole = user.getRole() != null ? user.getRole().name() : "UNKNOWN";
        } else if (auth != null && auth.getName() != null) {
            actorUsername = auth.getName();
        }
        auditEventRepository.save(new AuditEvent(
                actorId, actorUsername, actorRole, subjectEmployeeId,
                resourceType, resourceId, action, details
        ));
    }

    public List<AuditEvent> getRecentEvents() {
        return auditEventRepository.findTop100ByOrderByTimestampDesc();
    }

    public List<AuditEvent> getEventsForEmployee(Long employeeId) {
        return auditEventRepository.findBySubjectEmployeeIdOrderByTimestampDesc(employeeId);
    }
}
