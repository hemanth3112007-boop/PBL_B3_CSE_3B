-- V10: Phase 3 Private Defense-of-Work Comprehension Gate
CREATE TABLE IF NOT EXISTS defense_sessions (
    id BIGSERIAL PRIMARY KEY,
    trainee_id BIGINT NOT NULL REFERENCES trainees(id) ON DELETE CASCADE,
    skill_claim_id BIGINT REFERENCES skill_claims(id) ON DELETE SET NULL,
    skill_name VARCHAR(120) NOT NULL,
    work_title VARCHAR(200) NOT NULL,
    artifact_snippet TEXT NOT NULL,
    artifact_url VARCHAR(500),
    ai_assisted_disclosure BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(30) NOT NULL DEFAULT 'IN_PROGRESS',
    questions_json TEXT NOT NULL,
    answers_json TEXT,
    evaluation_json TEXT,
    comprehension_score INTEGER,
    socratic_feedback TEXT,
    evaluator_provider VARCHAR(80),
    promoted_evidence_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    evaluated_at TIMESTAMP,
    promoted_at TIMESTAMP
);

CREATE INDEX idx_defense_sessions_trainee ON defense_sessions (trainee_id, created_at DESC);