-- Migration V6: Appointments Table (Booking Domain)
-- Description: Creates appointments table for managing customer bookings

-- Create appointments table
CREATE TABLE appointments (
    id UUID PRIMARY KEY,
    tenant_id VARCHAR(255) NOT NULL,
    customer_id VARCHAR(255) NOT NULL,
    service_name VARCHAR(255) NOT NULL,
    service_duration BIGINT NOT NULL,
    start_time TIMESTAMP NOT NULL,
    duration BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL,
    calendar_event_id VARCHAR(255),
    source_call_id VARCHAR(255),
    customer_name VARCHAR(255),
    customer_phone VARCHAR(50),
    customer_email VARCHAR(255),
    notes TEXT,
    cancellation_reason VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    version BIGINT DEFAULT 0
);

-- Create indexes for appointments
CREATE INDEX idx_appointments_tenant ON appointments(tenant_id);
CREATE INDEX idx_appointments_status ON appointments(status);
CREATE INDEX idx_appointments_start_time ON appointments(start_time);
CREATE INDEX idx_appointments_tenant_status ON appointments(tenant_id, status);
CREATE INDEX idx_appointments_customer_phone ON appointments(tenant_id, customer_phone);
CREATE INDEX idx_appointments_calendar_event ON appointments(tenant_id, calendar_event_id);

-- Table comments
COMMENT ON TABLE appointments IS 'Customer appointments managed by the booking module';
COMMENT ON COLUMN appointments.tenant_id IS 'Reference to the tenant (multi-tenant isolation)';
COMMENT ON COLUMN appointments.status IS 'Appointment status: PENDING, CONFIRMED, CANCELLED, COMPLETED';
COMMENT ON COLUMN appointments.calendar_event_id IS 'Reference to external calendar event (Google Calendar, etc.)';
COMMENT ON COLUMN appointments.source_call_id IS 'Reference to the call that created this appointment';
COMMENT ON COLUMN appointments.version IS 'Optimistic locking version for concurrent updates';