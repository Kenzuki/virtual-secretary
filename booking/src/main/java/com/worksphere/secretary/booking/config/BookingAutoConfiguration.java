package com.worksphere.secretary.booking.config;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Autoconfiguration for the booking module.
 * Enables JPA repositories and component scanning.
 */
@Configuration
@ComponentScan("com.worksphere.secretary.booking")
@EntityScan(basePackages = {
        "com.worksphere.secretary.booking.domain",
        "com.worksphere.secretary.booking.infrastructure"
})
@EnableJpaRepositories(basePackages = {
        "com.worksphere.secretary.booking.repository",
        "com.worksphere.secretary.booking.infrastructure.eventstore",
        "com.worksphere.secretary.booking.infrastructure.outbox"
})
public class BookingAutoConfiguration {
}

