package com.worksphere.secretary.infrastructure.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Main configuration class that enables all @ConfigurationProperties.
 */
@Configuration
@EnableConfigurationProperties({
        ApiProperties.class,
        AiServiceProperties.class
})
public class ApplicationConfiguration {
}
