-- A valid catalog price (NUMERIC(12,2)) multiplied by the maximum accepted
-- 2,000 order units and taxed at up to 100% can exceed NUMERIC(12,2).
-- Keep catalog unit prices bounded while allowing all derived totals to fit.
ALTER TABLE orders ALTER COLUMN subtotal TYPE NUMERIC(16, 2);
ALTER TABLE orders ALTER COLUMN cgst_amount TYPE NUMERIC(16, 2);
ALTER TABLE orders ALTER COLUMN sgst_amount TYPE NUMERIC(16, 2);
ALTER TABLE orders ALTER COLUMN igst_amount TYPE NUMERIC(16, 2);
ALTER TABLE orders ALTER COLUMN shipping_fee TYPE NUMERIC(16, 2);
ALTER TABLE orders ALTER COLUMN grand_total TYPE NUMERIC(16, 2);

ALTER TABLE order_items ALTER COLUMN gst_amount TYPE NUMERIC(16, 2);
ALTER TABLE order_items ALTER COLUMN line_total TYPE NUMERIC(16, 2);

ALTER TABLE payment_transactions ALTER COLUMN amount TYPE NUMERIC(16, 2);

ALTER TABLE invoices ALTER COLUMN subtotal TYPE NUMERIC(16, 2);
ALTER TABLE invoices ALTER COLUMN cgst_amount TYPE NUMERIC(16, 2);
ALTER TABLE invoices ALTER COLUMN sgst_amount TYPE NUMERIC(16, 2);
ALTER TABLE invoices ALTER COLUMN igst_amount TYPE NUMERIC(16, 2);
ALTER TABLE invoices ALTER COLUMN grand_total TYPE NUMERIC(16, 2);
