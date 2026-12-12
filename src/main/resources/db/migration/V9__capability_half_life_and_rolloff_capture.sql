-- V9: Phase 2 Capability Half-Life & Roll-Off Delivery Capture
ALTER TABLE skill_claims ADD COLUMN verification_depth VARCHAR(30) NOT NULL DEFAULT 'SELF_CLAIMED';
ALTER TABLE skill_claims ADD COLUMN last_verified_at TIMESTAMP;
ALTER TABLE skill_claims ADD COLUMN last_artifact_summary VARCHAR(400);

CREATE INDEX idx_skill_claims_freshness ON skill_claims (trainee_id, last_verified_at);