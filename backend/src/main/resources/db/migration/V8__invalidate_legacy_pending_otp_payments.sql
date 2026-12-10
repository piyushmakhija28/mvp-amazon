-- V6 removes the recoverable OTP used by transactions already awaiting verification.
-- Fail those transactions and cancel their still-pending orders so inventory can be released.
UPDATE products p
SET stock_quantity = p.stock_quantity + (
        SELECT COALESCE(SUM(oi.quantity), 0)
        FROM order_items oi
        WHERE oi.product_id = p.id
          AND oi.order_id IN (
              SELECT pt.order_id
              FROM payment_transactions pt
              JOIN orders o ON o.id = pt.order_id
              WHERE pt.status = 'OTP_REQUIRED'
                AND pt.otp_hash IS NULL
                AND o.status = 'PAYMENT_PENDING'
          )
    ),
    version = p.version + 1,
    updated_at = CURRENT_TIMESTAMP
WHERE EXISTS (
    SELECT 1
    FROM order_items oi
    WHERE oi.product_id = p.id
      AND oi.order_id IN (
          SELECT pt.order_id
          FROM payment_transactions pt
          JOIN orders o ON o.id = pt.order_id
          WHERE pt.status = 'OTP_REQUIRED'
            AND pt.otp_hash IS NULL
            AND o.status = 'PAYMENT_PENDING'
      )
);

INSERT INTO order_timeline (order_id, status, note, changed_at)
SELECT o.id, 'CANCELLED', 'Pending payment was invalidated during the credential security upgrade.', CURRENT_TIMESTAMP
FROM orders o
WHERE o.status = 'PAYMENT_PENDING'
  AND o.id IN (
      SELECT pt.order_id
      FROM payment_transactions pt
      WHERE pt.status = 'OTP_REQUIRED'
        AND pt.otp_hash IS NULL
  );

UPDATE orders
SET status = 'CANCELLED',
    version = version + 1,
    updated_at = CURRENT_TIMESTAMP
WHERE status = 'PAYMENT_PENDING'
  AND id IN (
      SELECT pt.order_id
      FROM payment_transactions pt
      WHERE pt.status = 'OTP_REQUIRED'
        AND pt.otp_hash IS NULL
  );

UPDATE payment_transactions
SET status = 'FAILED',
    failure_reason = 'Pending payment invalidated during credential security upgrade; please place a new order.',
    processed_at = COALESCE(processed_at, CURRENT_TIMESTAMP),
    otp_expires_at = NULL,
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1
WHERE status = 'OTP_REQUIRED'
  AND otp_hash IS NULL;
