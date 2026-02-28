ALTER TABLE tenant_phone_numbers
    ADD COLUMN application_sid VARCHAR(34);

CREATE UNIQUE INDEX idx_tenant_phone_numbers_application_sid
    ON tenant_phone_numbers (application_sid)
    WHERE application_sid IS NOT NULL;
