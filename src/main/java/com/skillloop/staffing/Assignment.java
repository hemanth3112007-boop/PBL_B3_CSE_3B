package com.skillloop.staffing;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.skillloop.auth.User;
import com.skillloop.training.Trainee;
import jakarta.persistence.*;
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
    public LocalDateTime getDecidedAt() { return decidedAt; }
}
