-- Create customers table for tracking customer information across bookings
CREATE TABLE customers (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    email VARCHAR(255),
    created_at TIMESTAMP NOT NULL,
    last_contact_at TIMESTAMP,

    CONSTRAINT uq_customer_phone UNIQUE (tenant_id, phone_number)
);

-- Indexes for customer lookup
CREATE INDEX idx_customer_tenant_phone ON customers(tenant_id, phone_number);
CREATE INDEX idx_customer_tenant_email ON customers(tenant_id, email);
CREATE INDEX idx_customer_created ON customers(created_at);
