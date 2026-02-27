package com.worksphere.secretary.telephony.config;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.tenant.application.TenantContext;
import org.jspecify.annotations.NullMarked;
import org.springframework.core.task.TaskDecorator;

/**
 * Propagates the current {@link TenantContext} from the calling (HTTP) thread
 * to the worker thread managed by the async executor.
 *
 * <p>Capture happens in {@code decorate()} on the calling thread (before the task
 * is queued). Set/clear happen inside the returned {@code Runnable} on the worker thread.
 *
 * <p>Note: With {@code CallerRunsPolicy}, the calling (HTTP) thread itself runs the task.
 * The decorator still works correctly but will clear the context from the HTTP thread.
 * This is an acceptable trade-off for a saturation safety valve.
 */
public class TenantContextTaskDecorator implements TaskDecorator {

    @Override
    @NullMarked
    public Runnable decorate(Runnable runnable) {
        TenantId tenantId = TenantContext.getCurrentTenant(); // captured on calling thread
        return () -> {
            try {
                if (tenantId != null) {
                    TenantContext.setCurrentTenant(tenantId);
                }
                runnable.run();
            } finally {
                TenantContext.clear();
            }
        };
    }
}
