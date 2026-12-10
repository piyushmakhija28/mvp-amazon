-- Addresses are currently India-only per the product requirements.
ALTER TABLE addresses ADD CONSTRAINT ck_addresses_indian_postal_code
    CHECK (REGEXP_LIKE(postal_code, '^[1-9][0-9]{5}$'));
