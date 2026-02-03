package com.worksphere.secretary.telephony.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Auto-configuration for the telephony module.
 * <p>
 * This configuration:
 * - Enables component scanning for telephony services
 * - Enables JPA repositories
 * - Enables Twilio configuration properties
 * - Enables async processing for webhook callbacks
 */
@Configuration
@ComponentScan(basePackages = "com.worksphere.secretary.telephony")
@EntityScan(basePackages = "com.worksphere.secretary.telephony.domain")
@EnableJpaRepositories(basePackages = "com.worksphere.secretary.telephony.repository")
@EnableConfigurationProperties(TwilioProperties.class)
@EnableAsync
public class TelephonyAutoConfiguration {
}
