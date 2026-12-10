package com.skillloop.staffing;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.skillloop.auth.User;
import com.skillloop.claims.ClaimEnums;
import com.skillloop.training.Trainee;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "assigned_trainings")
public class AssignedTraining {

    public enum TrainingStatus {
        ASSIGNED,
        IN_PROGRESS,
        EVIDENCE_SUBMITTED,
        MANAGER_APPROVED,
        NEEDS_REVISION
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainee_id", nullable = false)
    private Trainee employee;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "project_role_id", nullable = false)
    private ProjectRole projectRole;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by_user_id")
    private User assignedBy;

    @Column(nullable = false, length = 120)
    private String targetSkillName;

    @Column(nullable = false, length = 1000)
    private String rationale;

    private LocalDate deadline;

    @Column(length = 1000)
    private String milestones;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ClaimEnums.EvidenceType requiredEvidenceType = ClaimEnums.EvidenceType.CERTIFICATE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TrainingStatus status = TrainingStatus.ASSIGNED;

    @Column(length = 200)
    private String submittedEvidenceTitle;

    @Column(length = 500)
    private String submittedEvidenceUrl;

    @Column(length = 500)
    private String managerReviewNotes;

    private LocalDateTime reviewedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime updatedAt = LocalDateTime.now();

    public AssignedTraining() {}

    public Long getId() { return id; }
    public Trainee getEmployee() { return employee; }
    public void setEmployee(Trainee employee) { this.employee = employee; }
    public ProjectRole getProjectRole() { return projectRole; }
    public void setProjectRole(ProjectRole projectRole) { this.projectRole = projectRole; }
    public User getAssignedBy() { return assignedBy; }
    public void setAssignedBy(User assignedBy) { this.assignedBy = assignedBy; }
    public String getTargetSkillName() { return targetSkillName; }
    public void setTargetSkillName(String targetSkillName) { this.targetSkillName = targetSkillName; }
    public String getRationale() { return rationale; }
    public void setRationale(String rationale) { this.rationale = rationale; }
    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }
    public String getMilestones() { return milestones; }
    public void setMilestones(String milestones) { this.milestones = milestones; }
    public ClaimEnums.EvidenceType getRequiredEvidenceType() { return requiredEvidenceType; }
    public void setRequiredEvidenceType(ClaimEnums.EvidenceType requiredEvidenceType) { this.requiredEvidenceType = requiredEvidenceType; }
    public TrainingStatus getStatus() { return status; }
    public void setStatus(TrainingStatus status) { this.status = status; }
    public String getSubmittedEvidenceTitle() { return submittedEvidenceTitle; }
    public void setSubmittedEvidenceTitle(String submittedEvidenceTitle) { this.submittedEvidenceTitle = submittedEvidenceTitle; }
    public String getSubmittedEvidenceUrl() { return submittedEvidenceUrl; }
    public void setSubmittedEvidenceUrl(String submittedEvidenceUrl) { this.submittedEvidenceUrl = submittedEvidenceUrl; }
    public String getManagerReviewNotes() { return managerReviewNotes; }
    public void setManagerReviewNotes(String managerReviewNotes) { this.managerReviewNotes = managerReviewNotes; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
