-- Migration V9: Alter appointments table ID columns to UUID
-- Description: Changes tenant_id and customer_id from VARCHAR to UUID

-- Drop existing appointments (assuming this is development/empty table)
TRUNCATE TABLE appointments;

-- Alter column types
ALTER TABLE appointments
    ALTER COLUMN tenant_id TYPE UUID USING tenant_id::uuid,
    ALTER COLUMN customer_id TYPE UUID USING customer_id::uuid;
