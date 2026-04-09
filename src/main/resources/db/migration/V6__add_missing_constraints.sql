-- =============================================
-- V6: Missing foreign key constraints
-- =============================================

-- order_reserve_requests: FK references to users, batches, and orders
ALTER TABLE order_reserve_requests
    ADD CONSTRAINT fk_order_reserve_customer FOREIGN KEY (customer_user_id) REFERENCES users(id),
    ADD CONSTRAINT fk_order_reserve_batch FOREIGN KEY (batch_id) REFERENCES surprise_bag_batches(id),
    ADD CONSTRAINT fk_order_reserve_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE SET NULL;

-- order_events: actor_user_id should reference users
ALTER TABLE order_events
    ADD CONSTRAINT fk_order_events_actor FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE SET NULL;

-- audit_logs: actor_user_id should reference users
ALTER TABLE audit_logs
    ADD CONSTRAINT fk_audit_logs_actor FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE SET NULL;
