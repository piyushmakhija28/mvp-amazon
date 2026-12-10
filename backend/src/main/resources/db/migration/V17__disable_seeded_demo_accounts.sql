-- Demo credentials are for local development only. Production operators provision a unique admin
-- account through BOOTSTRAP_ADMIN_EMAIL / BOOTSTRAP_ADMIN_PASSWORD on the first start after upgrade.
UPDATE users
SET enabled = FALSE,
    updated_at = CURRENT_TIMESTAMP
WHERE email IN ('buyer@amazonmvp.com', 'admin@amazonmvp.com');

-- V2 catalog rows are demo content with unverified HSN classifications and synthetic review aggregates.
UPDATE products
SET active = FALSE,
    updated_at = CURRENT_TIMESTAMP
WHERE sku IN (
    'ELC-1001', 'ELC-1002', 'ELC-1003', 'ELC-1004', 'ELC-1005',
    'FSH-2001', 'FSH-2002', 'FSH-2003', 'FSH-2004', 'FSH-2005',
    'HMK-3001', 'HMK-3002', 'HMK-3003', 'HMK-3004', 'HMK-3005',
    'BOK-4001', 'BOK-4002', 'BOK-4003', 'BOK-4004', 'BOK-4005',
    'APL-5001', 'APL-5002', 'APL-5003', 'APL-5004'
);
