-- V8 released inventory for OTP_REQUIRED orders, but this application does not deduct stock
-- until payment succeeds. Reverse only the V8 adjustment identified by its audit timeline note.
UPDATE products p
SET stock_quantity = p.stock_quantity - (
        SELECT COALESCE(SUM(oi.quantity), 0)
        FROM order_items oi
        JOIN orders o ON o.id = oi.order_id
        JOIN order_timeline ot ON ot.order_id = o.id
        WHERE oi.product_id = p.id
          AND o.status = 'CANCELLED'
          AND ot.status = 'CANCELLED'
          AND ot.note = 'Pending payment was invalidated during the credential security upgrade.'
    ),
    version = p.version + 1,
    updated_at = CURRENT_TIMESTAMP
WHERE EXISTS (
    SELECT 1
    FROM order_items oi
    JOIN orders o ON o.id = oi.order_id
    JOIN order_timeline ot ON ot.order_id = o.id
    WHERE oi.product_id = p.id
      AND o.status = 'CANCELLED'
      AND ot.status = 'CANCELLED'
      AND ot.note = 'Pending payment was invalidated during the credential security upgrade.'
);
