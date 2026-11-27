package com.skillloop.skills;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "resume_records")
public class ResumeRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long userId;

    private String fileName;
    private int wordCount;

    @Column(columnDefinition = "TEXT")
    private String extractedTextPreview;

    @Column(columnDefinition = "TEXT")
    private String extractedSkillsCsv;

    private String candidateName;
    private String candidateEmail;
    private String candidatePhone;

    @Column(columnDefinition = "TEXT")
    private String educationSummary;

    @Column(columnDefinition = "TEXT")
    private String experienceSummary;

    @Column(columnDefinition = "TEXT")
    private String projectsSummary;

    @Column(columnDefinition = "TEXT")
    private String certificationsSummary;

    private int qualityScore;
    private LocalDateTime updatedAt;

    public ResumeRecord() {}

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public int getWordCount() { return wordCount; }
    public void setWordCount(int wordCount) { this.wordCount = wordCount; }
    public String getExtractedTextPreview() { return extractedTextPreview; }
    public void setExtractedTextPreview(String extractedTextPreview) { this.extractedTextPreview = extractedTextPreview; }
    public String getExtractedSkillsCsv() { return extractedSkillsCsv; }
    public void setExtractedSkillsCsv(String extractedSkillsCsv) { this.extractedSkillsCsv = extractedSkillsCsv; }
    public String getCandidateName() { return candidateName; }
    public void setCandidateName(String candidateName) { this.candidateName = candidateName; }
    public String getCandidateEmail() { return candidateEmail; }
    public void setCandidateEmail(String candidateEmail) { this.candidateEmail = candidateEmail; }
    public String getCandidatePhone() { return candidatePhone; }
    public void setCandidatePhone(String candidatePhone) { this.candidatePhone = candidatePhone; }
    public String getEducationSummary() { return educationSummary; }
    public void setEducationSummary(String educationSummary) { this.educationSummary = educationSummary; }
    public String getExperienceSummary() { return experienceSummary; }
    public void setExperienceSummary(String experienceSummary) { this.experienceSummary = experienceSummary; }
    public String getProjectsSummary() { return projectsSummary; }
    public void setProjectsSummary(String projectsSummary) { this.projectsSummary = projectsSummary; }
    public String getCertificationsSummary() { return certificationsSummary; }
    public void setCertificationsSummary(String certificationsSummary) { this.certificationsSummary = certificationsSummary; }
    public int getQualityScore() { return qualityScore; }
    public void setQualityScore(int qualityScore) { this.qualityScore = qualityScore; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
