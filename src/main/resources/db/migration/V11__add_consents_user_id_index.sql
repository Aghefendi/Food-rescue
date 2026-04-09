-- =============================================
-- V11: Add index on consents.user_id
-- findByUserId queries filter by user_id alone;
-- without an index this results in a seq scan
-- =============================================

CREATE INDEX idx_consents_user_id ON consents(user_id);
