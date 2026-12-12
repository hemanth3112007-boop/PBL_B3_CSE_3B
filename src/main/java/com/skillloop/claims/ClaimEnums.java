package com.skillloop.claims;

public class ClaimEnums {
    public enum ClaimSource {
        SELF_REPORTED,
        RESUME_EXTRACTED,
        COURSE_COMPLETION,
        PROJECT_OUTCOME
    }

    public enum VisibilityState {
        PRIVATE,
        SUBMITTED,
        EMPLOYER_VISIBLE,
        WITHDRAWN
    }

    public enum VerificationStatus {
        UNVERIFIED,
        PENDING,
        DELIVERED,
        EMPLOYER_CONFIRMED,
        INDEPENDENTLY_CORROBORATED,
        REJECTED,
        DISPUTED,
        EXPIRED,
        APPEALED
    }

    public enum SubjectType {
        SKILL_CLAIM,
        CERTIFICATION,
        EMPLOYMENT_OUTCOME,
        PROJECT_RESULT
    }

    public enum ContactProvenance {
        CLAIMANT_SUPPLIED,
        ISSUER_DOMAIN_VERIFIED,
        INSTITUTE_REGISTRY
    }

    public enum EvidenceType {
        CERTIFICATE,
        ASSESSMENT,
        WORK_SAMPLE,
        PROJECT_DELIVERABLE,
        RESUME_QUOTE,
        OTHER
    }

    public enum VerificationDepth {
        SELF_CLAIMED,
        PEER_REVIEWED,
        TRAINING_VERIFIED,
        PROJECT_DELIVERED
    }

    public enum FreshnessBand {
        HOT,
        COOLING,
        DORMANT
    }
}
