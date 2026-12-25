-- FoodBridge Phase 2 idempotent migration.
-- Safe to run multiple times against an existing Phase 1 nonprofit_db database.
BEGIN;

CREATE TABLE IF NOT EXISTS audit_logs (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    command_name  VARCHAR(100) NOT NULL,
    description   TEXT NOT NULL,
    status        VARCHAR(20) NOT NULL CHECK (status IN ('EXECUTE', 'UNDO')),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_audit_logs_created_at ON audit_logs (created_at DESC, id DESC);

-- Communication Adapter columns (from database/phase2_communication.sql)
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS channel VARCHAR(20) NOT NULL DEFAULT 'IN_APP';
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS subject VARCHAR(200);
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS delivery_status VARCHAR(20) NOT NULL DEFAULT 'SENT';
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS external_reference VARCHAR(150);

-- Event ticketing & capacity columns
ALTER TABLE events ADD COLUMN IF NOT EXISTS capacity INT CHECK (capacity IS NULL OR capacity > 0);
ALTER TABLE event_registrations ADD COLUMN IF NOT EXISTS ticket_code VARCHAR(40) UNIQUE;
UPDATE event_registrations
SET ticket_code = 'TKT-E' || event_id || '-V' || volunteer_id || '-' || LPAD(id::text, 4, '0')
WHERE ticket_code IS NULL;

COMMIT;
