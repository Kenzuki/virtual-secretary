package com.worksphere.secretary.infrastructure.config;

import com.worksphere.secretary.infrastructure.security.SessionProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Main configuration class that enables all @ConfigurationProperties.
 */
@Configuration
@EnableConfigurationProperties({
        ApiProperties.class,
        AiServiceProperties.class,
        SessionProperties.class
})
@EnableJpaRepositories("com.worksphere.secretary.infrastructure.security")
@EntityScan("com.worksphere.secretary.infrastructure.security")
public class ApplicationConfiguration {
}
