-- FoodBridge Phase 2 - Communication Management (Habiba, H-02).
-- Idempotent: safe to run more than once, on a database created from schema.sql.
-- To be merged by Nader into phase2_migration.sql.
BEGIN;
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS channel VARCHAR(20) NOT NULL DEFAULT 'IN_APP';
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS subject VARCHAR(200);
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS delivery_status VARCHAR(20) NOT NULL DEFAULT 'SENT';
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS external_reference VARCHAR(150);
COMMIT;
