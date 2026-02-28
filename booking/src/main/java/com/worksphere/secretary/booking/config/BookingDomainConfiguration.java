package com.worksphere.secretary.booking.config;

import com.worksphere.secretary.booking.domain.service.AvailabilityChecker;
import com.worksphere.secretary.booking.domain.service.BookingService;
import com.worksphere.secretary.booking.domain.service.ReschedulingPolicy;
import com.worksphere.secretary.booking.infrastructure.security.BlindIndexService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Configuration for booking domain services.
 * Domain services are stateless and can be shared across the application.
 */
@Configuration
public class BookingDomainConfiguration {

    /**
     * Creates the ReschedulingPolicy domain service.
     * Configures business rules for rescheduling appointments.
     */
    @Bean
    public ReschedulingPolicy reschedulingPolicy() {
        // TODO: Make these configurable via application properties or tenant settings
        Duration minimumNotice = Duration.ofHours(24); // 24 hours notice required
        Duration maximumAdvance = Duration.ofDays(90); // Can book up to 90 days ahead
        return new ReschedulingPolicy(minimumNotice, maximumAdvance);
    }

    /**
     * Creates the BookingService domain service.
     * This service coordinates booking operations with business rule validation.
     */
    @Bean
    public BookingService bookingService(
            AvailabilityChecker availabilityChecker,
            ReschedulingPolicy reschedulingPolicy,
            BlindIndexService blindIndexService) {
        return new BookingService(availabilityChecker, reschedulingPolicy, blindIndexService);
    }

    // Note: AvailabilityChecker bean is provided by DefaultAvailabilityChecker
    // in the infrastructure package (will be replaced with calendar integration)
}
