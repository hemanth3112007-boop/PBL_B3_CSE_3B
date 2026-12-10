package com.skillloop.staffing;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "staffing_comparisons")
public class StaffingComparison {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_role_id", nullable = false)
    private ProjectRole projectRole;

    @Column(nullable = false, length = 128)
    private String inputVersionHash;

    @Column(nullable = false)
    private LocalDateTime lastRunAt = LocalDateTime.now();

    public StaffingComparison() {}

    public StaffingComparison(ProjectRole projectRole, String inputVersionHash) {
        this.projectRole = projectRole;
        this.inputVersionHash = inputVersionHash;
        this.lastRunAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public ProjectRole getProjectRole() { return projectRole; }
    public String getInputVersionHash() { return inputVersionHash; }
    public void setInputVersionHash(String inputVersionHash) { this.inputVersionHash = inputVersionHash; }
    public LocalDateTime getLastRunAt() { return lastRunAt; }
    public void setLastRunAt(LocalDateTime lastRunAt) { this.lastRunAt = lastRunAt; }
}
