ALTER TABLE products ADD CONSTRAINT ck_products_hsn_format
    CHECK (hsn_code IS NULL OR REGEXP_LIKE(hsn_code, '^[0-9]{4}([0-9]{2}){0,2}$'));
