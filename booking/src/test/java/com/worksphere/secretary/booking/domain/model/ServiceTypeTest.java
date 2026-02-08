package com.worksphere.secretary.booking.domain.model;

import com.worksphere.secretary.domain.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServiceTypeTest {

    @Test
    @DisplayName("should create ServiceType with name and duration")
    void shouldCreateServiceType() {
        ServiceType service = ServiceType.of("Haircut", 30);

        assertThat(service.name()).isEqualTo("Haircut");
        assertThat(service.getDurationMinutes()).isEqualTo(30);
        assertThat(service.duration()).isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    @DisplayName("should create ServiceType using Duration factory")
    void shouldCreateWithDuration() {
        ServiceType service = ServiceType.of("Massage", Duration.ofHours(1));

        assertThat(service.name()).isEqualTo("Massage");
        assertThat(service.getDurationMinutes()).isEqualTo(60);
    }

    @Test
    @DisplayName("should throw for blank service name")
    void shouldThrowForBlankName() {
        assertThatThrownBy(() -> ServiceType.of("", 30))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Service name cannot be blank");
    }

    @Test
    @DisplayName("should throw for whitespace-only name")
    void shouldThrowForWhitespaceName() {
        assertThatThrownBy(() -> ServiceType.of("   ", 30))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Service name cannot be blank");
    }

    @Test
    @DisplayName("should throw for zero duration")
    void shouldThrowForZeroDuration() {
        assertThatThrownBy(() -> ServiceType.of("Haircut", 0))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Service duration must be positive");
    }

    @Test
    @DisplayName("should throw for negative duration")
    void shouldThrowForNegativeDuration() {
        assertThatThrownBy(() -> ServiceType.of("Haircut", -10))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Service duration must be positive");
    }

    @Test
    @DisplayName("should implement value-based equality")
    void shouldImplementValueBasedEquality() {
        ServiceType service1 = ServiceType.of("Haircut", 30);
        ServiceType service2 = ServiceType.of("Haircut", 30);

        assertThat(service1).isEqualTo(service2);
        assertThat(service1.hashCode()).isEqualTo(service2.hashCode());
    }

    @Test
    @DisplayName("should not be equal when name differs")
    void shouldNotBeEqualWhenNameDiffers() {
        ServiceType service1 = ServiceType.of("Haircut", 30);
        ServiceType service2 = ServiceType.of("Massage", 30);

        assertThat(service1).isNotEqualTo(service2);
    }

    @Test
    @DisplayName("should not be equal when duration differs")
    void shouldNotBeEqualWhenDurationDiffers() {
        ServiceType service1 = ServiceType.of("Haircut", 30);
        ServiceType service2 = ServiceType.of("Haircut", 60);

        assertThat(service1).isNotEqualTo(service2);
    }
}
