package com.worksphere.secretary.knowledge.config;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Autoconfiguration for the Knowledge module.
 * <p>
 * Enables component scanning, JPA repositories, and entity scanning
 * for the knowledge module to work in the api-gateway context.
 */
@Configuration
@ComponentScan("com.worksphere.secretary.knowledge")
@EntityScan("com.worksphere.secretary.knowledge.domain")
@EnableJpaRepositories("com.worksphere.secretary.knowledge.infrastructure.persistence")
public class KnowledgeAutoConfiguration {
    // Autoconfiguration only - no beans to define
}
