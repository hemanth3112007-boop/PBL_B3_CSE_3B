package com.skillloop.exploration;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.skillloop.training.Trainee;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "private_explorations")
public class PrivateExploration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainee_id", nullable = false)
    private Trainee employee;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "target_role_id", nullable = false)
    private TargetRole targetRole;

    @Column(length = 1000)
    private String matchedSkillsCsv;

    @Column(length = 1000)
    private String missingSkillsCsv;

    @Column(length = 1000)
    private String uncertainSkillsCsv;

    @Column(nullable = false)
    private Double readinessPercentage;

    @Column(nullable = false, length = 300)
    private String readinessFormula;

    @Column(length = 2000)
    private String explanation;

    @Column(nullable = false, length = 128)
    private String inputVersionHash;

    @Column(nullable = false)
    private LocalDateTime lastRunAt = LocalDateTime.now();

    public PrivateExploration() {}

    public Long getId() { return id; }
    public Trainee getEmployee() { return employee; }
    public void setEmployee(Trainee employee) { this.employee = employee; }
    public TargetRole getTargetRole() { return targetRole; }
    public void setTargetRole(TargetRole targetRole) { this.targetRole = targetRole; }
    public String getMatchedSkillsCsv() { return matchedSkillsCsv; }
    public void setMatchedSkillsCsv(String matchedSkillsCsv) { this.matchedSkillsCsv = matchedSkillsCsv; }
    public String getMissingSkillsCsv() { return missingSkillsCsv; }
    public void setMissingSkillsCsv(String missingSkillsCsv) { this.missingSkillsCsv = missingSkillsCsv; }
    public String getUncertainSkillsCsv() { return uncertainSkillsCsv; }
    public void setUncertainSkillsCsv(String uncertainSkillsCsv) { this.uncertainSkillsCsv = uncertainSkillsCsv; }
    public Double getReadinessPercentage() { return readinessPercentage; }
    public void setReadinessPercentage(Double readinessPercentage) { this.readinessPercentage = readinessPercentage; }
    public String getReadinessFormula() { return readinessFormula; }
    public void setReadinessFormula(String readinessFormula) { this.readinessFormula = readinessFormula; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public String getInputVersionHash() { return inputVersionHash; }
    public void setInputVersionHash(String inputVersionHash) { this.inputVersionHash = inputVersionHash; }
    public LocalDateTime getLastRunAt() { return lastRunAt; }
    public void setLastRunAt(LocalDateTime lastRunAt) { this.lastRunAt = lastRunAt; }
}
