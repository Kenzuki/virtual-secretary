package com.worksphere.secretary.tenant.config;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Auto-configuration for the tenant module.
 * Enables JPA repositories and component scanning.
 */
@Configuration
@ComponentScan("com.worksphere.secretary.tenant")
@EntityScan("com.worksphere.secretary.tenant.domain")
@EnableJpaRepositories("com.worksphere.secretary.tenant.infrastructure.persistence")
public class TenantAutoConfiguration {
}
