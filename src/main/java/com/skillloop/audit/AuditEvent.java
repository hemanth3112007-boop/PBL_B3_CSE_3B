package com.skillloop.audit;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "audit_events")
public class AuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long actorUserId;

    @Column(length = 80)
    private String actorUsername;

    @Column(length = 40)
    private String actorRole;

    private Long subjectEmployeeId;

    @Column(nullable = false, length = 80)
    private String resourceType;

    private Long resourceId;

    @Column(nullable = false, length = 80)
    private String action;

    @Column(length = 1000)
    private String details;

    @Column(nullable = false, updatable = false)
    private LocalDateTime timestamp = LocalDateTime.now();

    public AuditEvent() {}

    public AuditEvent(Long actorUserId, String actorUsername, String actorRole, Long subjectEmployeeId,
                      String resourceType, Long resourceId, String action, String details) {
        this.actorUserId = actorUserId;
        this.actorUsername = actorUsername;
        this.actorRole = actorRole;
        this.subjectEmployeeId = subjectEmployeeId;
        this.resourceType = resourceType;
        this.resourceId = resourceId;
        this.action = action;
        this.details = details;
        this.timestamp = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getActorUserId() { return actorUserId; }
    public String getActorUsername() { return actorUsername; }
    public String getActorRole() { return actorRole; }
    public Long getSubjectEmployeeId() { return subjectEmployeeId; }
    public String getResourceType() { return resourceType; }
    public Long getResourceId() { return resourceId; }
    public String getAction() { return action; }
    public String getDetails() { return details; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
