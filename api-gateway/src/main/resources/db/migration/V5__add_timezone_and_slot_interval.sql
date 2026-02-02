-- Add timezone and default slot interval to tenants table
ALTER TABLE tenants
ADD COLUMN timezone VARCHAR(50) NOT NULL DEFAULT 'Europe/Warsaw',
ADD COLUMN default_slot_interval_minutes INTEGER NOT NULL DEFAULT 30;
