-- V2: Extend tenant schema with business configuration

-- Add new columns to tenants table
ALTER TABLE tenants
    ADD COLUMN greeting_message TEXT,
    ADD COLUMN voice_id VARCHAR(255),
    ADD COLUMN custom_system_prompt TEXT,
    ADD COLUMN faq_entries JSONB DEFAULT '{}'::jsonb,
    ADD COLUMN calendar_config JSONB DEFAULT '{"provider":"NONE","enabled":false}'::jsonb,
    ADD COLUMN escalation_policy JSONB DEFAULT '{"strategy":"IMMEDIATE_HANGUP","enabled":false}'::jsonb,
    ADD COLUMN pricing_plan VARCHAR(50) NOT NULL DEFAULT 'STARTER',
    ADD COLUMN monthly_minutes_used INTEGER NOT NULL DEFAULT 0;

-- Create business_hours table
CREATE TABLE business_hours (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    day_of_week VARCHAR(20) NOT NULL,
    open_time TIME,
    close_time TIME,
    is_closed BOOLEAN NOT NULL DEFAULT false,
    CONSTRAINT business_hours_day_check CHECK (
        day_of_week IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')
    ),
    CONSTRAINT business_hours_times_check CHECK (
        (is_closed = true) OR (open_time IS NOT NULL AND close_time IS NOT NULL)
    ),
    CONSTRAINT business_hours_unique_day UNIQUE (tenant_id, day_of_week)
);

-- Create services table
CREATE TABLE services (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    duration_minutes INTEGER NOT NULL,
    price DECIMAL(10, 2),
    is_active BOOLEAN NOT NULL DEFAULT true,
    CONSTRAINT services_duration_check CHECK (duration_minutes > 0),
    CONSTRAINT services_price_check CHECK (price IS NULL OR price >= 0)
);

-- Indexes for performance
CREATE INDEX idx_business_hours_tenant_id ON business_hours(tenant_id);
CREATE INDEX idx_business_hours_day_of_week ON business_hours(day_of_week);
CREATE INDEX idx_services_tenant_id ON services(tenant_id);
CREATE INDEX idx_services_is_active ON services(is_active) WHERE is_active = true;

-- GIN index for JSONB columns for efficient querying
CREATE INDEX idx_tenants_faq_entries ON tenants USING GIN (faq_entries);

-- Add check constraints for pricing plan
ALTER TABLE tenants
    ADD CONSTRAINT tenants_pricing_plan_check CHECK (
        pricing_plan IN ('STARTER', 'BUSINESS', 'PRO', 'ENTERPRISE')
    );

-- Comments for documentation
COMMENT ON COLUMN tenants.greeting_message IS 'Custom greeting message played to callers';
COMMENT ON COLUMN tenants.voice_id IS 'ElevenLabs voice ID for text-to-speech';
COMMENT ON COLUMN tenants.custom_system_prompt IS 'Customized AI system prompt for this tenant';
COMMENT ON COLUMN tenants.faq_entries IS 'Frequently asked questions as JSON key-value pairs';
COMMENT ON COLUMN tenants.calendar_config IS 'Calendar integration configuration (provider, credentials)';
COMMENT ON COLUMN tenants.escalation_policy IS 'Policy for escalating calls to humans';
COMMENT ON COLUMN tenants.pricing_plan IS 'Current subscription plan tier';
COMMENT ON COLUMN tenants.monthly_minutes_used IS 'Minutes consumed in current billing period';

COMMENT ON TABLE business_hours IS 'Operating hours per day of week for each tenant';
COMMENT ON COLUMN business_hours.day_of_week IS 'Day of the week (MONDAY-SUNDAY)';
COMMENT ON COLUMN business_hours.is_closed IS 'Whether the business is closed on this day';

COMMENT ON TABLE services IS 'Services offered by tenant organizations';
COMMENT ON COLUMN services.duration_minutes IS 'Default duration of the service in minutes';
COMMENT ON COLUMN services.price IS 'Price of the service (optional)';
COMMENT ON COLUMN services.is_active IS 'Whether the service is currently offered';
