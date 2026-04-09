-- =============================================
-- V10: Add index on favorite_stores.store_id
-- PK is (user_id, store_id) which doesn't help
-- queries filtering by store_id alone
-- =============================================

CREATE INDEX idx_favorite_stores_store_id ON favorite_stores(store_id);
