package com.skillloop.staffing;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.skillloop.auth.User;
import com.skillloop.training.Trainee;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "assignments")
public class Assignment {

    public enum Decision { PROPOSED, ASSIGNED, REJECTED, COMPLETED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "project_role_id", nullable = false)
    private ProjectRole projectRole;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainee_id", nullable = false)
    private Trainee employee;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "decided_by_user_id", nullable = false)
    private User decidedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Decision decision = Decision.ASSIGNED;

    @Column(nullable = false, length = 1000)
    private String rationale;

    @Column(name = "allocation_percent", nullable = false, columnDefinition = "integer default 100")
    private Integer allocationPercent = 100;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "soft_lock_expires_at")
    private LocalDateTime softLockExpiresAt;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(name = "hold_reason", length = 300)
    private String holdReason;

    @Column(nullable = false, updatable = false)
    private LocalDateTime decidedAt = LocalDateTime.now();

    public Assignment() {}

    public Long getId() { return id; }
    public ProjectRole getProjectRole() { return projectRole; }
    public void setProjectRole(ProjectRole projectRole) { this.projectRole = projectRole; }
    public Trainee getEmployee() { return employee; }
    public void setEmployee(Trainee employee) { this.employee = employee; }
    public User getDecidedBy() { return decidedBy; }
    public void setDecidedBy(User decidedBy) { this.decidedBy = decidedBy; }
    public Decision getDecision() { return decision; }
    public void setDecision(Decision decision) { this.decision = decision; }
    public String getRationale() { return rationale; }
    public void setRationale(String rationale) { this.rationale = rationale; }
    public Integer getAllocationPercent() {
        return allocationPercent != null ? allocationPercent : 100;
    }
    public void setAllocationPercent(Integer allocationPercent) { this.allocationPercent = allocationPercent; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public LocalDateTime getSoftLockExpiresAt() { return softLockExpiresAt; }
    public void setSoftLockExpiresAt(LocalDateTime softLockExpiresAt) { this.softLockExpiresAt = softLockExpiresAt; }
    public LocalDateTime getReleasedAt() { return releasedAt; }
    public void setReleasedAt(LocalDateTime releasedAt) { this.releasedAt = releasedAt; }
    public String getHoldReason() { return holdReason; }
    public void setHoldReason(String holdReason) { this.holdReason = holdReason; }
    public LocalDateTime getDecidedAt() { return decidedAt; }

    public boolean isSoftLockExpired(LocalDateTime now) {
        return decision == Decision.PROPOSED
                && softLockExpiresAt != null
                && !softLockExpiresAt.isAfter(now);
    }

    public boolean isActiveAssigned(LocalDate today) {
        return decision == Decision.ASSIGNED
                && releasedAt == null
                && (endDate == null || !endDate.isBefore(today));
    }

    public boolean isActiveSoftLock(LocalDateTime now) {
        return decision == Decision.PROPOSED
                && releasedAt == null
                && (softLockExpiresAt == null || softLockExpiresAt.isAfter(now));
    }
}