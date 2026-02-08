package com.worksphere.secretary.tenant.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PricingPlanTest {

    @Test
    @DisplayName("should have all required plan tiers")
    void shouldHaveAllPlanTiers() {
        assertThat(PricingPlan.values()).containsExactlyInAnyOrder(
                PricingPlan.STARTER,
                PricingPlan.BUSINESS,
                PricingPlan.PRO,
                PricingPlan.ENTERPRISE
        );
    }

    @Test
    @DisplayName("should have correct minute limits per plan")
    void shouldHaveCorrectMinuteLimits() {
        assertThat(PricingPlan.STARTER.getMonthlyMinutesLimit()).isEqualTo(100);
        assertThat(PricingPlan.BUSINESS.getMonthlyMinutesLimit()).isEqualTo(500);
        assertThat(PricingPlan.PRO.getMonthlyMinutesLimit()).isEqualTo(1500);
        assertThat(PricingPlan.ENTERPRISE.getMonthlyMinutesLimit()).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    @DisplayName("should be within limit when usage is under threshold")
    void shouldBeWithinLimitWhenUnderThreshold() {
        assertThat(PricingPlan.STARTER.isWithinLimit(50)).isTrue();
        assertThat(PricingPlan.STARTER.isWithinLimit(100)).isTrue();
        assertThat(PricingPlan.BUSINESS.isWithinLimit(499)).isTrue();
        assertThat(PricingPlan.PRO.isWithinLimit(1500)).isTrue();
    }

    @Test
    @DisplayName("should exceed limit when usage is over threshold")
    void shouldExceedLimitWhenOverThreshold() {
        assertThat(PricingPlan.STARTER.isWithinLimit(101)).isFalse();
        assertThat(PricingPlan.BUSINESS.isWithinLimit(501)).isFalse();
        assertThat(PricingPlan.PRO.isWithinLimit(1501)).isFalse();
    }

    @Test
    @DisplayName("ENTERPRISE should never exceed limit")
    void enterpriseShouldNeverExceedLimit() {
        assertThat(PricingPlan.ENTERPRISE.isWithinLimit(Integer.MAX_VALUE)).isTrue();
        assertThat(PricingPlan.ENTERPRISE.isWithinLimit(1_000_000)).isTrue();
    }
}
