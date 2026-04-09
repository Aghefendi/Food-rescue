-- =============================================================
-- V20: Seed data for development / integration testing
-- Activates store #1 and inserts surprise bag batches
-- =============================================================

-- 1. Activate store #1 (Istanbul bakery) so discovery queries find it
UPDATE stores
   SET merchant_status = 'ACTIVE',
       category        = 'BAKERY'
 WHERE id = 1;

-- 2. Insert surprise bag batches with future sale_end_at
--    Using store_id=1, created_by=2 (merchant user)

-- Bakery batch (Istanbul)
INSERT INTO surprise_bag_batches
    (store_id, title, description, estimated_retail_value, sale_price, currency,
     stock_total, reserved_qty, redeemed_qty, cancelled_qty,
     pickup_start_at, pickup_end_at, sale_end_at,
     status, food_safety_disclaimer, allergen_note, created_by)
VALUES
    (1, 'Surprise Bakery Box',
     'Fresh pastries and bread from today',
     80.00, 29.90, 'TRY',
     10, 0, 0, 0,
     NOW() + INTERVAL '1 hour',
     NOW() + INTERVAL '4 hours',
     NOW() + INTERVAL '3 hours',
     'PUBLISHED',
     'Consume within 24 hours of pickup.',
     'May contain gluten, eggs, dairy.',
     2),

    (1, 'Premium Pastry Bag',
     'Assorted premium pastries',
     120.00, 45.00, 'TRY',
     5, 0, 0, 0,
     NOW() + INTERVAL '2 hours',
     NOW() + INTERVAL '5 hours',
     NOW() + INTERVAL '4 hours',
     'PUBLISHED',
     'Consume within 24 hours of pickup.',
     'May contain nuts, gluten, dairy.',
     2),

    (1, 'Budget Bread Bag',
     'Fresh bread selection',
     50.00, 19.90, 'TRY',
     8, 0, 0, 0,
     NOW() + INTERVAL '1 hour',
     NOW() + INTERVAL '3 hours',
     NOW() + INTERVAL '2 hours',
     'PUBLISHED',
     'Consume within 48 hours of pickup.',
     NULL,
     2);
