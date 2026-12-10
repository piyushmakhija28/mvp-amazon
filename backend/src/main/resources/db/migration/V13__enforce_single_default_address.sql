-- Keep a nullable owner key only for default rows. A normal unique constraint
-- then permits many non-default addresses (NULL values) but only one default
-- address per user on both PostgreSQL and H2.
UPDATE addresses a SET is_default = FALSE
WHERE a.is_default = TRUE
  AND a.id <> (
      SELECT MAX(other_address.id)
      FROM addresses other_address
      WHERE other_address.user_id = a.user_id AND other_address.is_default = TRUE
  );

ALTER TABLE addresses ADD COLUMN default_user_id BIGINT;
UPDATE addresses SET default_user_id = user_id WHERE is_default = TRUE;
ALTER TABLE addresses ADD CONSTRAINT ck_addresses_default_owner
    CHECK ((is_default = TRUE AND default_user_id = user_id)
        OR (is_default = FALSE AND default_user_id IS NULL));
CREATE UNIQUE INDEX uq_addresses_one_default_per_user ON addresses(default_user_id);
