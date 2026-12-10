package com.skillloop.claims;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.skillloop.training.Trainee;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "verification_requests")
public class VerificationRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainee_id", nullable = false)
    private Trainee employee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ClaimEnums.SubjectType subjectType;

    @Column(nullable = false)
    private Long subjectId;

    @Column(length = 150)
    private String issuerName;

    @Column(length = 150)
    private String issuerContactEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ClaimEnums.ContactProvenance contactProvenance = ClaimEnums.ContactProvenance.CLAIMANT_SUPPLIED;

    @Column(length = 120)
    private String certificateOrRefId;

    @Column(nullable = false)
    private boolean consentGiven = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ClaimEnums.VisibilityState visibilityChoice = ClaimEnums.VisibilityState.EMPLOYER_VISIBLE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ClaimEnums.VerificationStatus status = ClaimEnums.VerificationStatus.PENDING;

    @Column(length = 500)
    private String reviewerNotes;

    @Column(nullable = false)
    private boolean conflictFlag = false;

    @Column(length = 500)
    private String conflictDetails;

    private LocalDateTime expiresAt;

    @Column(length = 500)
    private String appealReason;

    @Column(length = 80)
    private String reviewedBy;

    private LocalDateTime reviewedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime updatedAt = LocalDateTime.now();

    public VerificationRequest() {}

    public Long getId() { return id; }
    public Trainee getEmployee() { return employee; }
    public void setEmployee(Trainee employee) { this.employee = employee; }
    public ClaimEnums.SubjectType getSubjectType() { return subjectType; }
    public void setSubjectType(ClaimEnums.SubjectType subjectType) { this.subjectType = subjectType; }
    public Long getSubjectId() { return subjectId; }
    public void setSubjectId(Long subjectId) { this.subjectId = subjectId; }
    public String getIssuerName() { return issuerName; }
    public void setIssuerName(String issuerName) { this.issuerName = issuerName; }
    public String getIssuerContactEmail() { return issuerContactEmail; }
    public void setIssuerContactEmail(String issuerContactEmail) { this.issuerContactEmail = issuerContactEmail; }
    public ClaimEnums.ContactProvenance getContactProvenance() { return contactProvenance; }
    public void setContactProvenance(ClaimEnums.ContactProvenance contactProvenance) { this.contactProvenance = contactProvenance; }
    public String getCertificateOrRefId() { return certificateOrRefId; }
    public void setCertificateOrRefId(String certificateOrRefId) { this.certificateOrRefId = certificateOrRefId; }
    public boolean isConsentGiven() { return consentGiven; }
    public void setConsentGiven(boolean consentGiven) { this.consentGiven = consentGiven; }
    public ClaimEnums.VisibilityState getVisibilityChoice() { return visibilityChoice; }
    public void setVisibilityChoice(ClaimEnums.VisibilityState visibilityChoice) { this.visibilityChoice = visibilityChoice; }
    public ClaimEnums.VerificationStatus getStatus() { return status; }
    public void setStatus(ClaimEnums.VerificationStatus status) { this.status = status; }
    public String getReviewerNotes() { return reviewerNotes; }
    public void setReviewerNotes(String reviewerNotes) { this.reviewerNotes = reviewerNotes; }
    public boolean isConflictFlag() { return conflictFlag; }
    public void setConflictFlag(boolean conflictFlag) { this.conflictFlag = conflictFlag; }
    public String getConflictDetails() { return conflictDetails; }
    public void setConflictDetails(String conflictDetails) { this.conflictDetails = conflictDetails; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public String getAppealReason() { return appealReason; }
    public void setAppealReason(String appealReason) { this.appealReason = appealReason; }
    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
