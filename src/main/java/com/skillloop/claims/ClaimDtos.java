package com.skillloop.claims;

import com.skillloop.skills.SkillEnums;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

public class ClaimDtos {

    public static class CreateClaimRequest {
        @NotBlank(message = "Skill name is required")
        private String skillName;
        private ClaimEnums.ClaimSource source = ClaimEnums.ClaimSource.SELF_REPORTED;
        private SkillEnums.ProficiencyLevel proficiency = SkillEnums.ProficiencyLevel.INTERMEDIATE;
        private String evidenceQuote;
        private ClaimEnums.VisibilityState visibility = ClaimEnums.VisibilityState.PRIVATE;

        public String getSkillName() { return skillName; }
        public void setSkillName(String skillName) { this.skillName = skillName; }
        public ClaimEnums.ClaimSource getSource() { return source; }
        public void setSource(ClaimEnums.ClaimSource source) { this.source = source; }
        public SkillEnums.ProficiencyLevel getProficiency() { return proficiency; }
        public void setProficiency(SkillEnums.ProficiencyLevel proficiency) { this.proficiency = proficiency; }
        public String getEvidenceQuote() { return evidenceQuote; }
        public void setEvidenceQuote(String evidenceQuote) { this.evidenceQuote = evidenceQuote; }
        public ClaimEnums.VisibilityState getVisibility() { return visibility; }
        public void setVisibility(ClaimEnums.VisibilityState visibility) { this.visibility = visibility; }
    }

    public static class UpdateClaimRequest {
        private SkillEnums.ProficiencyLevel proficiency;
        private String evidenceQuote;
        private ClaimEnums.VisibilityState visibility;

        public SkillEnums.ProficiencyLevel getProficiency() { return proficiency; }
        public void setProficiency(SkillEnums.ProficiencyLevel proficiency) { this.proficiency = proficiency; }
        public String getEvidenceQuote() { return evidenceQuote; }
        public void setEvidenceQuote(String evidenceQuote) { this.evidenceQuote = evidenceQuote; }
        public ClaimEnums.VisibilityState getVisibility() { return visibility; }
        public void setVisibility(ClaimEnums.VisibilityState visibility) { this.visibility = visibility; }
    }

    public static class CreateEvidenceRequest {
        private Long skillClaimId;
        private ClaimEnums.EvidenceType evidenceType = ClaimEnums.EvidenceType.WORK_SAMPLE;
        @NotBlank(message = "Title is required")
        private String title;
        private String urlOrReference;
        private ClaimEnums.VisibilityState visibility = ClaimEnums.VisibilityState.PRIVATE;

        public Long getSkillClaimId() { return skillClaimId; }
        public void setSkillClaimId(Long skillClaimId) { this.skillClaimId = skillClaimId; }
        public ClaimEnums.EvidenceType getEvidenceType() { return evidenceType; }
        public void setEvidenceType(ClaimEnums.EvidenceType evidenceType) { this.evidenceType = evidenceType; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getUrlOrReference() { return urlOrReference; }
        public void setUrlOrReference(String urlOrReference) { this.urlOrReference = urlOrReference; }
        public ClaimEnums.VisibilityState getVisibility() { return visibility; }
        public void setVisibility(ClaimEnums.VisibilityState visibility) { this.visibility = visibility; }
    }

    public static class CreateVerificationRequest {
        @NotNull(message = "Subject type is required")
        private ClaimEnums.SubjectType subjectType;
        @NotNull(message = "Subject ID is required")
        private Long subjectId;
        @NotBlank(message = "Issuer name is required")
        private String issuerName;
        private String issuerContactEmail;
        private ClaimEnums.ContactProvenance contactProvenance = ClaimEnums.ContactProvenance.CLAIMANT_SUPPLIED;
        private String certificateOrRefId;
        private boolean consentGiven = false;
        private ClaimEnums.VisibilityState visibilityChoice = ClaimEnums.VisibilityState.EMPLOYER_VISIBLE;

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
    }

    public static class ReviewVerificationRequest {
        @NotNull(message = "New status is required")
        private ClaimEnums.VerificationStatus newStatus;
        private String reviewerNotes;
        private boolean conflictFlag;
        private String conflictDetails;
        private boolean initiatedByAi = false;

        public ClaimEnums.VerificationStatus getNewStatus() { return newStatus; }
        public void setNewStatus(ClaimEnums.VerificationStatus newStatus) { this.newStatus = newStatus; }
        public String getReviewerNotes() { return reviewerNotes; }
        public void setReviewerNotes(String reviewerNotes) { this.reviewerNotes = reviewerNotes; }
        public boolean isConflictFlag() { return conflictFlag; }
        public void setConflictFlag(boolean conflictFlag) { this.conflictFlag = conflictFlag; }
        public String getConflictDetails() { return conflictDetails; }
        public void setConflictDetails(String conflictDetails) { this.conflictDetails = conflictDetails; }
        public boolean isInitiatedByAi() { return initiatedByAi; }
        public void setInitiatedByAi(boolean initiatedByAi) { this.initiatedByAi = initiatedByAi; }
    }

    public static class AppealRequest {
        @NotBlank(message = "Appeal reason is required")
        private String reason;

        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }

    public record SkillClaimView(
            Long id,
            Long skillId,
            String skillName,
            String normalizedKey,
            ClaimEnums.ClaimSource source,
            SkillEnums.ProficiencyLevel proficiency,
            Double extractionConfidence,
            String evidenceQuote,
            ClaimEnums.VisibilityState visibility,
            ClaimEnums.VerificationStatus verificationStatus,
            String modelName,
            String promptVersion,
            LocalDateTime extractedAt,
            boolean correctedByEmployee,
            boolean citedInCompletedAssignment,
            List<EvidenceView> evidences,
            ClaimEnums.VerificationDepth verificationDepth,
            ClaimEnums.FreshnessBand freshnessBand,
            LocalDateTime lastVerifiedAt,
            long daysSinceVerified,
            String lastArtifactSummary
    ) {}

    public record EvidenceView(
            Long id,
            Long skillClaimId,
            ClaimEnums.EvidenceType evidenceType,
            String title,
            String urlOrReference,
            ClaimEnums.VisibilityState visibility,
            LocalDateTime createdAt
    ) {}

    public record VerificationRequestView(
            Long id,
            Long employeeId,
            String employeeName,
            ClaimEnums.SubjectType subjectType,
            Long subjectId,
            String issuerName,
            String issuerContactEmail,
            ClaimEnums.ContactProvenance contactProvenance,
            String certificateOrRefId,
            boolean consentGiven,
            ClaimEnums.VisibilityState visibilityChoice,
            ClaimEnums.VerificationStatus status,
            String reviewerNotes,
            boolean conflictFlag,
            String conflictDetails,
            LocalDateTime expiresAt,
            String appealReason,
            String reviewedBy,
            LocalDateTime reviewedAt,
            LocalDateTime createdAt,
            List<VerificationStatusHistory> history
    ) {}
}
