-- V7: Uniqueness constraints matching Optional<> JPA queries & foreign-key performance indexes

CREATE UNIQUE INDEX IF NOT EXISTS uq_skill_claims_trainee_skill
    ON skill_claims (trainee_id, skill_id);

CREATE UNIQUE INDEX IF NOT EXISTS uq_memberships_user_org_role
    ON memberships (user_id, organization_id, role);

CREATE INDEX IF NOT EXISTS idx_skill_claims_trainee_visibility
    ON skill_claims (trainee_id, visibility);

CREATE INDEX IF NOT EXISTS idx_evidences_skill_claim_id
    ON evidences (skill_claim_id);

CREATE INDEX IF NOT EXISTS idx_verification_requests_trainee_id
    ON verification_requests (trainee_id);

CREATE INDEX IF NOT EXISTS idx_assigned_trainings_trainee_id
    ON assigned_trainings (trainee_id);

CREATE INDEX IF NOT EXISTS idx_audit_events_subject_employee_id
    ON audit_events (subject_employee_id);

CREATE INDEX IF NOT EXISTS idx_audit_events_timestamp
    ON audit_events (timestamp);