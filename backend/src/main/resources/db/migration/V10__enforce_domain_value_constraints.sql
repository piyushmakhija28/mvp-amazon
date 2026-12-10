-- Keep core commerce invariants true even when writes bypass request validation.
ALTER TABLE products ADD CONSTRAINT ck_products_price_positive CHECK (price > 0);
ALTER TABLE products ADD CONSTRAINT ck_products_mrp_not_below_price CHECK (mrp >= price);
ALTER TABLE products ADD CONSTRAINT ck_products_stock_nonnegative CHECK (stock_quantity >= 0);
ALTER TABLE products ADD CONSTRAINT ck_products_rating_range CHECK (average_rating >= 0 AND average_rating <= 5);
ALTER TABLE products ADD CONSTRAINT ck_products_review_count_nonnegative CHECK (review_count >= 0);
ALTER TABLE products ADD CONSTRAINT ck_products_gst_rate_range CHECK (gst_rate_percent >= 0 AND gst_rate_percent <= 100);

ALTER TABLE cart_items ADD CONSTRAINT ck_cart_items_quantity_range CHECK (quantity BETWEEN 1 AND 20);
ALTER TABLE reviews ADD CONSTRAINT ck_reviews_rating_range CHECK (rating BETWEEN 1 AND 5);

ALTER TABLE orders ADD CONSTRAINT ck_orders_subtotal_nonnegative CHECK (subtotal >= 0);
ALTER TABLE orders ADD CONSTRAINT ck_orders_cgst_nonnegative CHECK (cgst_amount >= 0);
ALTER TABLE orders ADD CONSTRAINT ck_orders_sgst_nonnegative CHECK (sgst_amount >= 0);
ALTER TABLE orders ADD CONSTRAINT ck_orders_igst_nonnegative CHECK (igst_amount >= 0);
ALTER TABLE orders ADD CONSTRAINT ck_orders_shipping_nonnegative CHECK (shipping_fee >= 0);
ALTER TABLE orders ADD CONSTRAINT ck_orders_grand_total_nonnegative CHECK (grand_total >= 0);

ALTER TABLE order_items ADD CONSTRAINT ck_order_items_quantity_range CHECK (quantity BETWEEN 1 AND 20);
ALTER TABLE order_items ADD CONSTRAINT ck_order_items_unit_price_nonnegative CHECK (unit_price >= 0);
ALTER TABLE order_items ADD CONSTRAINT ck_order_items_gst_nonnegative CHECK (gst_amount >= 0);
ALTER TABLE order_items ADD CONSTRAINT ck_order_items_total_nonnegative CHECK (line_total >= 0);

ALTER TABLE payment_transactions ADD CONSTRAINT ck_payment_transactions_amount_positive CHECK (amount > 0);
ALTER TABLE payment_transactions ADD CONSTRAINT ck_payment_transactions_attempt_count CHECK (attempt_count BETWEEN 0 AND 3);

ALTER TABLE two_factor_challenges ADD CONSTRAINT ck_two_factor_attempt_count CHECK (attempt_count BETWEEN 0 AND 3);
ALTER TABLE two_factor_challenges ADD CONSTRAINT ck_two_factor_resend_count CHECK (resend_count BETWEEN 0 AND 3);
