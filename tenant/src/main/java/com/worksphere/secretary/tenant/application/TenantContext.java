package com.worksphere.secretary.tenant.application;

import com.worksphere.secretary.domain.common.TenantId;

/**
 * Thread-local context for current tenant.
 * Provides tenant isolation across the application.
 */
public class TenantContext {
    private static final ThreadLocal<TenantId> currentTenant = new ThreadLocal<>();

    public static void setCurrentTenant(TenantId tenantId) {
        currentTenant.set(tenantId);
    }

    public static TenantId getCurrentTenant() {
        return currentTenant.get();
    }

    public static void clear() {
        currentTenant.remove();
    }
}
