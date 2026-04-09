-- =============================================
-- V7: Prevent duplicate pickup slots for same store/day/time
-- =============================================

ALTER TABLE store_pickup_slots
    ADD CONSTRAINT uq_store_pickup_slot_store_day_time
    UNIQUE (store_id, day_of_week, start_time);
