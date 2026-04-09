-- =============================================
-- V8: Add rejection_reason and updated_at to stores
-- =============================================

ALTER TABLE stores
    ADD COLUMN rejection_reason VARCHAR(1000),
    ADD COLUMN updated_at TIMESTAMPTZ;

UPDATE stores SET updated_at = created_at WHERE updated_at IS NULL;
