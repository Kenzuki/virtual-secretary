package com.worksphere.secretary.knowledge.infrastructure.openai;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OpenAICircuitBreakerTest {

    private OpenAICircuitBreaker circuitBreaker;

    @BeforeEach
    void setUp() {
        // threshold=3, recovery=60s for tests
        circuitBreaker = new OpenAICircuitBreaker(3, 60_000);
    }

    @Test
    void testClosedState_AllowsRequests() {
        assertThat(circuitBreaker.allowRequest(OpenAICircuitBreaker.OperationType.EMBED)).isTrue();
        assertThat(circuitBreaker.getState(OpenAICircuitBreaker.OperationType.EMBED))
                .isEqualTo(OpenAICircuitBreaker.State.CLOSED);
    }

    @Test
    void testFailureThreshold_OpensCircuit() {
        // Two failures should not open
        circuitBreaker.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
        circuitBreaker.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
        assertThat(circuitBreaker.getState(OpenAICircuitBreaker.OperationType.EMBED))
                .isEqualTo(OpenAICircuitBreaker.State.CLOSED);

        // Third failure hits the threshold
        circuitBreaker.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
        assertThat(circuitBreaker.getState(OpenAICircuitBreaker.OperationType.EMBED))
                .isEqualTo(OpenAICircuitBreaker.State.OPEN);
    }

    @Test
    void testOpenState_BlocksRequests() {
        // Open the circuit
        for (int i = 0; i < 3; i++) {
            circuitBreaker.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
        }

        assertThat(circuitBreaker.getState(OpenAICircuitBreaker.OperationType.EMBED))
                .isEqualTo(OpenAICircuitBreaker.State.OPEN);
        assertThat(circuitBreaker.allowRequest(OpenAICircuitBreaker.OperationType.EMBED)).isFalse();
    }

    @Test
    void testRecoveryTimeout_TransitionsToHalfOpen() {
        // Use a very short recovery timeout
        OpenAICircuitBreaker fastRecovery = new OpenAICircuitBreaker(3, 50); // 50ms

        for (int i = 0; i < 3; i++) {
            fastRecovery.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
        }
        assertThat(fastRecovery.getState(OpenAICircuitBreaker.OperationType.EMBED))
                .isEqualTo(OpenAICircuitBreaker.State.OPEN);

        // Wait for recovery timeout to pass
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Should allow the probe request (transitions to HALF_OPEN)
        assertThat(fastRecovery.allowRequest(OpenAICircuitBreaker.OperationType.EMBED)).isTrue();
        assertThat(fastRecovery.getState(OpenAICircuitBreaker.OperationType.EMBED))
                .isEqualTo(OpenAICircuitBreaker.State.HALF_OPEN);
    }

    @Test
    void testHalfOpenSuccess_ClosesCircuit() {
        OpenAICircuitBreaker fastRecovery = new OpenAICircuitBreaker(3, 50);

        for (int i = 0; i < 3; i++) {
            fastRecovery.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
        }

        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Probe request transitions to HALF_OPEN
        fastRecovery.allowRequest(OpenAICircuitBreaker.OperationType.EMBED);
        assertThat(fastRecovery.getState(OpenAICircuitBreaker.OperationType.EMBED))
                .isEqualTo(OpenAICircuitBreaker.State.HALF_OPEN);

        // Success in HALF_OPEN closes the circuit
        fastRecovery.recordSuccess(OpenAICircuitBreaker.OperationType.EMBED);
        assertThat(fastRecovery.getState(OpenAICircuitBreaker.OperationType.EMBED))
                .isEqualTo(OpenAICircuitBreaker.State.CLOSED);
        assertThat(fastRecovery.allowRequest(OpenAICircuitBreaker.OperationType.EMBED)).isTrue();
    }

    @Test
    void testHalfOpen_OnlyOneProbeAllowed() throws InterruptedException {
        OpenAICircuitBreaker fastRecovery = new OpenAICircuitBreaker(3, 50);

        for (int i = 0; i < 3; i++) {
            fastRecovery.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
        }
        Thread.sleep(100);

        // First call transitions OPEN → HALF_OPEN and is the probe
        boolean first = fastRecovery.allowRequest(OpenAICircuitBreaker.OperationType.EMBED);
        // Second call in HALF_OPEN must be rejected (probe already in flight)
        boolean second = fastRecovery.allowRequest(OpenAICircuitBreaker.OperationType.EMBED);

        assertThat(first).isTrue();
        assertThat(second).isFalse();
        assertThat(fastRecovery.getState(OpenAICircuitBreaker.OperationType.EMBED))
                .isEqualTo(OpenAICircuitBreaker.State.HALF_OPEN);
    }

    @Test
    void testHalfOpenFailure_ReOpensCircuit() {
        OpenAICircuitBreaker fastRecovery = new OpenAICircuitBreaker(3, 50);

        for (int i = 0; i < 3; i++) {
            fastRecovery.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
        }

        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Probe request transitions to HALF_OPEN
        fastRecovery.allowRequest(OpenAICircuitBreaker.OperationType.EMBED);
        assertThat(fastRecovery.getState(OpenAICircuitBreaker.OperationType.EMBED))
                .isEqualTo(OpenAICircuitBreaker.State.HALF_OPEN);

        // Failure in HALF_OPEN re-opens the circuit
        fastRecovery.recordFailure(OpenAICircuitBreaker.OperationType.EMBED);
        assertThat(fastRecovery.getState(OpenAICircuitBreaker.OperationType.EMBED))
                .isEqualTo(OpenAICircuitBreaker.State.OPEN);
        assertThat(fastRecovery.allowRequest(OpenAICircuitBreaker.OperationType.EMBED)).isFalse();
    }
}
