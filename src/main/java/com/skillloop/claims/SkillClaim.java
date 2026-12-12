package com.skillloop.claims;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.skillloop.skills.Skill;
import com.skillloop.skills.SkillEnums;
import com.skillloop.training.Trainee;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "skill_claims")
public class SkillClaim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainee_id", nullable = false)
    private Trainee employee;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ClaimEnums.ClaimSource source = ClaimEnums.ClaimSource.SELF_REPORTED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SkillEnums.ProficiencyLevel proficiency = SkillEnums.ProficiencyLevel.INTERMEDIATE;

    private Double extractionConfidence;

    @Column(length = 1000)
    private String evidenceQuote;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ClaimEnums.VisibilityState visibility = ClaimEnums.VisibilityState.PRIVATE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ClaimEnums.VerificationStatus verificationStatus = ClaimEnums.VerificationStatus.UNVERIFIED;

    @Column(length = 80)
    private String modelName;

    @Column(length = 40)
    private String promptVersion;

    private LocalDateTime extractedAt;

    @Column(nullable = false)
    private boolean correctedByEmployee = false;

    @Column(nullable = false)
    private boolean citedInCompletedAssignment = false;

    private LocalDateTime withdrawnAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_depth", nullable = false, length = 30, columnDefinition = "varchar(30) default 'SELF_CLAIMED'")
    private ClaimEnums.VerificationDepth verificationDepth = ClaimEnums.VerificationDepth.SELF_CLAIMED;

    @Column(name = "last_verified_at")
    private LocalDateTime lastVerifiedAt;

    @Column(name = "last_artifact_summary", length = 400)
    private String lastArtifactSummary;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime updatedAt = LocalDateTime.now();

    public SkillClaim() {}

    public SkillClaim(Trainee employee, Skill skill, ClaimEnums.ClaimSource source,
                      SkillEnums.ProficiencyLevel proficiency, ClaimEnums.VisibilityState visibility) {
        this.employee = employee;
        this.skill = skill;
        this.source = source;
        this.proficiency = proficiency != null ? proficiency : SkillEnums.ProficiencyLevel.INTERMEDIATE;
        this.visibility = visibility != null ? visibility : ClaimEnums.VisibilityState.PRIVATE;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Trainee getEmployee() { return employee; }
    public void setEmployee(Trainee employee) { this.employee = employee; }
    public Skill getSkill() { return skill; }
    public void setSkill(Skill skill) { this.skill = skill; }
    public ClaimEnums.ClaimSource getSource() { return source; }
    public void setSource(ClaimEnums.ClaimSource source) { this.source = source; }
    public SkillEnums.ProficiencyLevel getProficiency() { return proficiency; }
    public void setProficiency(SkillEnums.ProficiencyLevel proficiency) { this.proficiency = proficiency; }
    public Double getExtractionConfidence() { return extractionConfidence; }
    public void setExtractionConfidence(Double extractionConfidence) { this.extractionConfidence = extractionConfidence; }
    public String getEvidenceQuote() { return evidenceQuote; }
    public void setEvidenceQuote(String evidenceQuote) { this.evidenceQuote = evidenceQuote; }
    public ClaimEnums.VisibilityState getVisibility() { return visibility; }
    public void setVisibility(ClaimEnums.VisibilityState visibility) { this.visibility = visibility; }
    public ClaimEnums.VerificationStatus getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(ClaimEnums.VerificationStatus verificationStatus) { this.verificationStatus = verificationStatus; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public String getPromptVersion() { return promptVersion; }
    public void setPromptVersion(String promptVersion) { this.promptVersion = promptVersion; }
    public LocalDateTime getExtractedAt() { return extractedAt; }
    public void setExtractedAt(LocalDateTime extractedAt) { this.extractedAt = extractedAt; }
    public boolean isCorrectedByEmployee() { return correctedByEmployee; }
    public void setCorrectedByEmployee(boolean correctedByEmployee) { this.correctedByEmployee = correctedByEmployee; }
    public boolean isCitedInCompletedAssignment() { return citedInCompletedAssignment; }
    public void setCitedInCompletedAssignment(boolean citedInCompletedAssignment) { this.citedInCompletedAssignment = citedInCompletedAssignment; }
    public LocalDateTime getWithdrawnAt() { return withdrawnAt; }
    public void setWithdrawnAt(LocalDateTime withdrawnAt) { this.withdrawnAt = withdrawnAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public ClaimEnums.VerificationDepth getVerificationDepth() {
        return verificationDepth != null ? verificationDepth : ClaimEnums.VerificationDepth.SELF_CLAIMED;
    }
    public void setVerificationDepth(ClaimEnums.VerificationDepth verificationDepth) { this.verificationDepth = verificationDepth; }
    public LocalDateTime getLastVerifiedAt() { return lastVerifiedAt; }
    public void setLastVerifiedAt(LocalDateTime lastVerifiedAt) { this.lastVerifiedAt = lastVerifiedAt; }
    public String getLastArtifactSummary() { return lastArtifactSummary; }
    public void setLastArtifactSummary(String lastArtifactSummary) { this.lastArtifactSummary = lastArtifactSummary; }

    public ClaimEnums.VerificationDepth resolveEffectiveDepth() {
        if (verificationDepth != null && verificationDepth != ClaimEnums.VerificationDepth.SELF_CLAIMED) {
            return verificationDepth;
        }
        if (source == ClaimEnums.ClaimSource.PROJECT_OUTCOME) {
            return ClaimEnums.VerificationDepth.PROJECT_DELIVERED;
        }
        if (verificationStatus == ClaimEnums.VerificationStatus.EMPLOYER_CONFIRMED
                || verificationStatus == ClaimEnums.VerificationStatus.INDEPENDENTLY_CORROBORATED) {
            return source == ClaimEnums.ClaimSource.COURSE_COMPLETION
                    ? ClaimEnums.VerificationDepth.TRAINING_VERIFIED
                    : ClaimEnums.VerificationDepth.PEER_REVIEWED;
        }
        return ClaimEnums.VerificationDepth.SELF_CLAIMED;
    }

    public long computeDaysSinceVerified(LocalDateTime now) {
        LocalDateTime anchor = lastVerifiedAt != null
                ? lastVerifiedAt
                : (updatedAt != null ? updatedAt : createdAt);
        if (anchor == null || now == null) return 0;
        return Math.max(0, ChronoUnit.DAYS.between(anchor, now));
    }

    public ClaimEnums.FreshnessBand computeFreshnessBand(LocalDateTime now) {
        long days = computeDaysSinceVerified(now);
        if (days <= 90) return ClaimEnums.FreshnessBand.HOT;
        if (days <= 270) return ClaimEnums.FreshnessBand.COOLING;
        return ClaimEnums.FreshnessBand.DORMANT;
    }
}
