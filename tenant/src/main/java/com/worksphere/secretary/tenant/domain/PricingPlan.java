package com.worksphere.secretary.tenant.domain;

/**
 * Enum representing pricing plan tiers.
 */
public enum PricingPlan {
    STARTER(100),
    BUSINESS(500),
    PRO(1500),
    ENTERPRISE(Integer.MAX_VALUE);

    private final int monthlyMinutesLimit;

    PricingPlan(int monthlyMinutesLimit) {
        this.monthlyMinutesLimit = monthlyMinutesLimit;
    }

    public int getMonthlyMinutesLimit() {
        return monthlyMinutesLimit;
    }

    public boolean isWithinLimit(int usedMinutes) {
        return usedMinutes <= monthlyMinutesLimit;
    }
}
