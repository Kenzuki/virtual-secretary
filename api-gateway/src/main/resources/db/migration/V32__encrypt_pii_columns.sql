-- Widen columns to hold Base64(IV+ciphertext+tag) — up to 500 chars for long strings
ALTER TABLE customers ALTER COLUMN name TYPE VARCHAR(500);
ALTER TABLE customers ALTER COLUMN phone_number TYPE VARCHAR(500);
ALTER TABLE customers ALTER COLUMN email TYPE VARCHAR(500);
ALTER TABLE appointments ALTER COLUMN customer_name TYPE VARCHAR(500);
ALTER TABLE appointments ALTER COLUMN customer_phone TYPE VARCHAR(500);
ALTER TABLE appointments ALTER COLUMN customer_email TYPE VARCHAR(500);

-- Add blind index columns
ALTER TABLE customers ADD COLUMN phone_number_index VARCHAR(64);
ALTER TABLE customers ADD COLUMN email_index VARCHAR(64);
ALTER TABLE appointments ADD COLUMN customer_phone_index VARCHAR(64);

-- Move unique constraint from phone_number to (tenant_id, phone_number_index)
ALTER TABLE customers DROP CONSTRAINT IF EXISTS uq_customer_phone;
-- The JPA-generated constraint name may differ; also drop by column if needed:
ALTER TABLE customers DROP CONSTRAINT IF EXISTS customers_phone_number_key;
CREATE UNIQUE INDEX uq_customer_phone_index ON customers(tenant_id, phone_number_index)
    WHERE phone_number_index IS NOT NULL;
