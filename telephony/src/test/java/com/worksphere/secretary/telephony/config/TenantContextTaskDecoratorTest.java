package com.worksphere.secretary.telephony.config;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.tenant.application.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class TenantContextTaskDecoratorTest {

    private final TenantContextTaskDecorator decorator = new TenantContextTaskDecorator();

    @AfterEach
    void clearContext() {
        TenantContext.clear();
    }

    @Test
    void shouldPropagateCurrentTenantToWorkerThread() throws InterruptedException {
        TenantId tenantId = TenantId.generate();
        TenantContext.setCurrentTenant(tenantId);

        AtomicReference<TenantId> capturedOnWorker = new AtomicReference<>();

        Runnable decorated = decorator.decorate(() -> capturedOnWorker.set(TenantContext.getCurrentTenant()));

        Thread worker = new Thread(decorated);
        worker.start();
        worker.join();

        assertThat(capturedOnWorker.get()).isEqualTo(tenantId);
    }

    @Test
    void shouldClearTenantFromWorkerThreadAfterTaskCompletes() throws InterruptedException {
        TenantId tenantId = TenantId.generate();
        TenantContext.setCurrentTenant(tenantId);

        AtomicReference<TenantId> contextAfterTask = new AtomicReference<>(TenantId.generate()); // non-null sentinel

        Runnable decorated = decorator.decorate(() -> { /* task body — does nothing */ });

        Thread worker = new Thread(() -> {
            decorated.run();
            contextAfterTask.set(TenantContext.getCurrentTenant());
        });
        worker.start();
        worker.join();

        assertThat(contextAfterTask.get()).isNull();
    }

    @Test
    void shouldClearTenantEvenWhenTaskThrows() throws InterruptedException {
        TenantId tenantId = TenantId.generate();
        TenantContext.setCurrentTenant(tenantId);

        AtomicReference<TenantId> contextAfterTask = new AtomicReference<>(TenantId.generate());

        Runnable decorated = decorator.decorate(() -> { throw new RuntimeException("task failure"); });

        Thread worker = new Thread(() -> {
            try {
                decorated.run();
            } catch (RuntimeException ignored) {
                // expected
            }
            contextAfterTask.set(TenantContext.getCurrentTenant());
        });
        worker.start();
        worker.join();

        assertThat(contextAfterTask.get()).isNull();
    }

    @Test
    void shouldWorkCorrectlyWhenNoTenantOnCallingThread() throws InterruptedException {
        // calling thread has no tenant set
        assertThat(TenantContext.getCurrentTenant()).isNull();

        AtomicReference<TenantId> capturedOnWorker = new AtomicReference<>(TenantId.generate()); // sentinel

        Runnable decorated = decorator.decorate(() -> capturedOnWorker.set(TenantContext.getCurrentTenant()));

        Thread worker = new Thread(decorated);
        worker.start();
        worker.join();

        assertThat(capturedOnWorker.get()).isNull();
    }
}
