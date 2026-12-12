package com.skillloop.defense;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.skillloop.claims.SkillClaim;
import com.skillloop.training.Trainee;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "defense_sessions")
public class DefenseSession {

    public enum DefenseStatus {
        IN_PROGRESS,
        NEEDS_STUDY,
        PASSED,
        PROMOTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainee_id", nullable = false)
    private Trainee employee;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "skill_claim_id")
    private SkillClaim skillClaim;

    @Column(name = "skill_name", nullable = false, length = 120)
    private String skillName;

    @Column(name = "work_title", nullable = false, length = 200)
    private String workTitle;

    @Column(name = "artifact_snippet", nullable = false, columnDefinition = "TEXT")
    private String artifactSnippet;

    @Column(name = "artifact_url", length = 500)
    private String artifactUrl;

    @Column(name = "ai_assisted_disclosure", nullable = false)
    private boolean aiAssistedDisclosure = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DefenseStatus status = DefenseStatus.IN_PROGRESS;

    @Column(name = "questions_json", nullable = false, columnDefinition = "TEXT")
    private String questionsJson;

    @Column(name = "answers_json", columnDefinition = "TEXT")
    private String answersJson;

    @Column(name = "evaluation_json", columnDefinition = "TEXT")
    private String evaluationJson;

    @Column(name = "comprehension_score")
    private Integer comprehensionScore;

    @Column(name = "socratic_feedback", columnDefinition = "TEXT")
    private String socraticFeedback;

    @Column(name = "evaluator_provider", length = 80)
    private String evaluatorProvider;

    @Column(name = "promoted_evidence_id")
    private Long promotedEvidenceId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "evaluated_at")
    private LocalDateTime evaluatedAt;

    @Column(name = "promoted_at")
    private LocalDateTime promotedAt;

    public DefenseSession() {}

    public Long getId() { return id; }
    public Trainee getEmployee() { return employee; }
    public void setEmployee(Trainee employee) { this.employee = employee; }
    public SkillClaim getSkillClaim() { return skillClaim; }
    public void setSkillClaim(SkillClaim skillClaim) { this.skillClaim = skillClaim; }
    public String getSkillName() { return skillName; }
    public void setSkillName(String skillName) { this.skillName = skillName; }
    public String getWorkTitle() { return workTitle; }
    public void setWorkTitle(String workTitle) { this.workTitle = workTitle; }
    public String getArtifactSnippet() { return artifactSnippet; }
    public void setArtifactSnippet(String artifactSnippet) { this.artifactSnippet = artifactSnippet; }
    public String getArtifactUrl() { return artifactUrl; }
    public void setArtifactUrl(String artifactUrl) { this.artifactUrl = artifactUrl; }
    public boolean isAiAssistedDisclosure() { return aiAssistedDisclosure; }
    public void setAiAssistedDisclosure(boolean aiAssistedDisclosure) { this.aiAssistedDisclosure = aiAssistedDisclosure; }
    public DefenseStatus getStatus() { return status; }
    public void setStatus(DefenseStatus status) { this.status = status; }
    public String getQuestionsJson() { return questionsJson; }
    public void setQuestionsJson(String questionsJson) { this.questionsJson = questionsJson; }
    public String getAnswersJson() { return answersJson; }
    public void setAnswersJson(String answersJson) { this.answersJson = answersJson; }
    public String getEvaluationJson() { return evaluationJson; }
    public void setEvaluationJson(String evaluationJson) { this.evaluationJson = evaluationJson; }
    public Integer getComprehensionScore() { return comprehensionScore; }
    public void setComprehensionScore(Integer comprehensionScore) { this.comprehensionScore = comprehensionScore; }
    public String getSocraticFeedback() { return socraticFeedback; }
    public void setSocraticFeedback(String socraticFeedback) { this.socraticFeedback = socraticFeedback; }
    public String getEvaluatorProvider() { return evaluatorProvider; }
    public void setEvaluatorProvider(String evaluatorProvider) { this.evaluatorProvider = evaluatorProvider; }
    public Long getPromotedEvidenceId() { return promotedEvidenceId; }
    public void setPromotedEvidenceId(Long promotedEvidenceId) { this.promotedEvidenceId = promotedEvidenceId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getEvaluatedAt() { return evaluatedAt; }
    public void setEvaluatedAt(LocalDateTime evaluatedAt) { this.evaluatedAt = evaluatedAt; }
    public LocalDateTime getPromotedAt() { return promotedAt; }
    public void setPromotedAt(LocalDateTime promotedAt) { this.promotedAt = promotedAt; }
}