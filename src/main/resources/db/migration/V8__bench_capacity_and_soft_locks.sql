-- V8: Phase 1 Bench Capacity Ledger, Rolling Horizons & 14-Day Expiring Soft-Locks
ALTER TABLE assignments ADD COLUMN allocation_percent INTEGER NOT NULL DEFAULT 100;
ALTER TABLE assignments ADD COLUMN start_date DATE;
ALTER TABLE assignments ADD COLUMN end_date DATE;
ALTER TABLE assignments ADD COLUMN soft_lock_expires_at TIMESTAMP;
ALTER TABLE assignments ADD COLUMN released_at TIMESTAMP;
ALTER TABLE assignments ADD COLUMN hold_reason VARCHAR(300);

CREATE INDEX idx_assignments_emp_decision ON assignments (trainee_id, decision);
CREATE INDEX idx_assignments_end_date ON assignments (end_date);
CREATE INDEX idx_assignments_soft_lock ON assignments (soft_lock_expires_at);