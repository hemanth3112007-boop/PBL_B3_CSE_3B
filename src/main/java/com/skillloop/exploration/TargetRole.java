package com.skillloop.exploration;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.skillloop.training.Trainee;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "target_roles")
public class TargetRole {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainee_id", nullable = false)
    private Trainee employee;

    @Column(nullable = false, length = 150)
    private String companyName;

    @Column(nullable = false, length = 150)
    private String roleTitle;

    @Column(length = 4000)
    private String jobDescriptionText;

    @Column(length = 1000)
    private String requiredSkillsCsv;

    @Column(length = 1000)
    private String preferredSkillsCsv;

    @Column(length = 500)
    private String sourceUrl;

    private LocalDateTime retrievedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public TargetRole() {}

    public Long getId() { return id; }
    public Trainee getEmployee() { return employee; }
    public void setEmployee(Trainee employee) { this.employee = employee; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getRoleTitle() { return roleTitle; }
    public void setRoleTitle(String roleTitle) { this.roleTitle = roleTitle; }
    public String getJobDescriptionText() { return jobDescriptionText; }
    public void setJobDescriptionText(String jobDescriptionText) { this.jobDescriptionText = jobDescriptionText; }
    public String getRequiredSkillsCsv() { return requiredSkillsCsv; }
    public void setRequiredSkillsCsv(String requiredSkillsCsv) { this.requiredSkillsCsv = requiredSkillsCsv; }
    public String getPreferredSkillsCsv() { return preferredSkillsCsv; }
    public void setPreferredSkillsCsv(String preferredSkillsCsv) { this.preferredSkillsCsv = preferredSkillsCsv; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public LocalDateTime getRetrievedAt() { return retrievedAt; }
    public void setRetrievedAt(LocalDateTime retrievedAt) { this.retrievedAt = retrievedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
