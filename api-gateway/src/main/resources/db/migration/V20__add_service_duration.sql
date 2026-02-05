-- Add duration_minutes column to services table
ALTER TABLE services
ADD COLUMN duration_minutes INTEGER NOT NULL DEFAULT 60;

-- Add comment explaining the column
COMMENT ON COLUMN services.duration_minutes IS 'Duration of the service in minutes (used for availability checks)';
