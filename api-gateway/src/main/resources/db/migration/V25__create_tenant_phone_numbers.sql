CREATE TABLE tenant_phone_numbers (
    id           UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    UUID         NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    phone_number VARCHAR(20)  NOT NULL,
    is_active    BOOLEAN      NOT NULL DEFAULT TRUE,
    label        VARCHAR(100),
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_tenant_phone_numbers_phone UNIQUE (phone_number)
);
CREATE INDEX idx_tenant_phone_numbers_phone ON tenant_phone_numbers(phone_number) WHERE is_active = TRUE;
CREATE INDEX idx_tenant_phone_numbers_tenant_id ON tenant_phone_numbers(tenant_id);
