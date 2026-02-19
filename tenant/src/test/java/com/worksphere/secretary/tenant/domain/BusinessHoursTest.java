package com.worksphere.secretary.tenant.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BusinessHoursTest {

    private static final UUID TENANT_ID = UUID.randomUUID();
    private static final LocalTime NINE_AM = LocalTime.of(9, 0);
    private static final LocalTime FIVE_PM = LocalTime.of(17, 0);

    @Test
    @DisplayName("should create open business hours")
    void shouldCreateOpenBusinessHours() {
        BusinessHours hours = new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, NINE_AM, FIVE_PM);

        assertThat(hours.getTenantId()).isEqualTo(TENANT_ID);
        assertThat(hours.getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(hours.getOpenTime()).isEqualTo(NINE_AM);
        assertThat(hours.getCloseTime()).isEqualTo(FIVE_PM);
        assertThat(hours.isClosed()).isFalse();
        assertThat(hours.isOpen()).isTrue();
    }

    @Test
    @DisplayName("should create closed day using factory method")
    void shouldCreateClosedDay() {
        BusinessHours hours = BusinessHours.closed(TENANT_ID, DayOfWeek.SUNDAY);

        assertThat(hours.getDayOfWeek()).isEqualTo(DayOfWeek.SUNDAY);
        assertThat(hours.isClosed()).isTrue();
        assertThat(hours.isOpen()).isFalse();
    }

    @Test
    @DisplayName("should throw when close time is before open time")
    void shouldThrowWhenCloseBeforeOpen() {
        assertThatThrownBy(() -> new BusinessHours(TENANT_ID, DayOfWeek.MONDAY,
                FIVE_PM, NINE_AM))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Close time must be after open time");
    }

    @Test
    @DisplayName("should throw when open time is null for non-closed day")
    void shouldThrowWhenOpenTimeNullForOpenDay() {
        assertThatThrownBy(() -> new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, null, FIVE_PM))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Open and close times must be set");
    }

    @Test
    @DisplayName("should throw when close time is null for non-closed day")
    void shouldThrowWhenCloseTimeNullForOpenDay() {
        assertThatThrownBy(() -> new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, NINE_AM, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Open and close times must be set");
    }

    @Test
    @DisplayName("should confirm time within business hours")
    void shouldConfirmTimeWithinHours() {
        BusinessHours hours = new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, NINE_AM, FIVE_PM);

        assertThat(hours.isWithinHours(NINE_AM)).isTrue();
        assertThat(hours.isWithinHours(LocalTime.of(12, 0))).isTrue();
        assertThat(hours.isWithinHours(FIVE_PM)).isTrue();
    }

    @Test
    @DisplayName("should reject time outside business hours")
    void shouldRejectTimeOutsideHours() {
        BusinessHours hours = new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, NINE_AM, FIVE_PM);

        assertThat(hours.isWithinHours(LocalTime.of(8, 59))).isFalse();
        assertThat(hours.isWithinHours(LocalTime.of(17, 1))).isFalse();
        assertThat(hours.isWithinHours(LocalTime.of(22, 0))).isFalse();
    }

    @Test
    @DisplayName("should return false for isWithinHours when closed")
    void shouldReturnFalseWhenClosed() {
        BusinessHours hours = BusinessHours.closed(TENANT_ID, DayOfWeek.SUNDAY);

        assertThat(hours.isWithinHours(LocalTime.of(12, 0))).isFalse();
    }

    @Test
    @DisplayName("should generate unique IDs")
    void shouldGenerateUniqueIds() {
        BusinessHours hours1 = new BusinessHours(TENANT_ID, DayOfWeek.MONDAY, NINE_AM, FIVE_PM);
        BusinessHours hours2 = new BusinessHours(TENANT_ID, DayOfWeek.TUESDAY, NINE_AM, FIVE_PM);

        assertThat(hours1.getId()).isNotEqualTo(hours2.getId());
    }

    @Test
    @DisplayName("should throw when tenant ID is null")
    void shouldThrowWhenTenantIdNull() {
        assertThatThrownBy(() -> new BusinessHours(null, DayOfWeek.MONDAY, NINE_AM, FIVE_PM))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tenant ID cannot be null");
    }

    @Test
    @DisplayName("should throw when day of week is null")
    void shouldThrowWhenDayOfWeekNull() {
        assertThatThrownBy(() -> new BusinessHours(TENANT_ID, null, NINE_AM, FIVE_PM))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Day of week cannot be null");
    }

    @Test
    @DisplayName("should throw when tenant ID is null for closed day")
    void shouldThrowWhenTenantIdNullForClosedDay() {
        assertThatThrownBy(() -> BusinessHours.closed(null, DayOfWeek.SUNDAY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tenant ID cannot be null");
    }

    @Test
    @DisplayName("should throw when day of week is null for closed day")
    void shouldThrowWhenDayOfWeekNullForClosedDay() {
        assertThatThrownBy(() -> BusinessHours.closed(TENANT_ID, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Day of week cannot be null");
    }
}
