ALTER TABLE services
    ADD CONSTRAINT uq_services_tenant_id_name UNIQUE (tenant_id, name);
