package com.worksphere.secretary.telephony.infrastructure.elevenlabs;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ElevenLabsCircuitBreakerTest {

    private ElevenLabsCircuitBreaker circuitBreaker;

    @BeforeEach
    void setUp() {
        circuitBreaker = new ElevenLabsCircuitBreaker(3, 60_000);
    }

    @Test
    void testClosedState_AllowsRequests() {
        assertThat(circuitBreaker.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE)).isTrue();
        assertThat(circuitBreaker.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.CLOSED);
    }

    @Test
    void testFailureThreshold_OpensCircuit() {
        // Two failures should not open
        circuitBreaker.recordFailure(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        circuitBreaker.recordFailure(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        assertThat(circuitBreaker.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.CLOSED);

        // Third failure hits the threshold
        circuitBreaker.recordFailure(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        assertThat(circuitBreaker.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.OPEN);
    }

    @Test
    void testOpenState_BlocksRequests() {
        for (int i = 0; i < 3; i++) {
            circuitBreaker.recordFailure(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        }

        assertThat(circuitBreaker.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.OPEN);
        assertThat(circuitBreaker.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE)).isFalse();
    }

    @Test
    void testRecoveryTimeout_TransitionsToHalfOpen() {
        ElevenLabsCircuitBreaker fastRecovery = new ElevenLabsCircuitBreaker(3, 50); // 50ms

        for (int i = 0; i < 3; i++) {
            fastRecovery.recordFailure(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        }
        assertThat(fastRecovery.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.OPEN);

        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Should allow the probe request (transitions to HALF_OPEN)
        assertThat(fastRecovery.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE)).isTrue();
        assertThat(fastRecovery.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.HALF_OPEN);
    }

    @Test
    void testHalfOpenOnlyAllowsOneProbe() {
        ElevenLabsCircuitBreaker fastRecovery = new ElevenLabsCircuitBreaker(3, 50);

        for (int i = 0; i < 3; i++) {
            fastRecovery.recordFailure(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        }

        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // First request claims the probe slot
        assertThat(fastRecovery.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE)).isTrue();
        assertThat(fastRecovery.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.HALF_OPEN);

        // Subsequent requests are rejected while probe is in flight
        assertThat(fastRecovery.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE)).isFalse();
        assertThat(fastRecovery.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE)).isFalse();
    }

    @Test
    void testHalfOpenSuccess_ClosesCircuit() {
        ElevenLabsCircuitBreaker fastRecovery = new ElevenLabsCircuitBreaker(3, 50);

        for (int i = 0; i < 3; i++) {
            fastRecovery.recordFailure(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        }

        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Probe request transitions to HALF_OPEN
        fastRecovery.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        assertThat(fastRecovery.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.HALF_OPEN);

        // Success in HALF_OPEN closes the circuit
        fastRecovery.recordSuccess(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        assertThat(fastRecovery.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.CLOSED);
        assertThat(fastRecovery.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE)).isTrue();
    }

    @Test
    void testHalfOpenFailure_ReOpensCircuit() {
        ElevenLabsCircuitBreaker fastRecovery = new ElevenLabsCircuitBreaker(3, 50);

        for (int i = 0; i < 3; i++) {
            fastRecovery.recordFailure(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        }

        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Probe request transitions to HALF_OPEN
        fastRecovery.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        assertThat(fastRecovery.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.HALF_OPEN);

        // Failure in HALF_OPEN re-opens the circuit
        fastRecovery.recordFailure(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE);
        assertThat(fastRecovery.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.OPEN);
        assertThat(fastRecovery.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE)).isFalse();
    }

    @Test
    void testIndependentOperationTypes() {
        // Open the CONNECT circuit
        for (int i = 0; i < 3; i++) {
            circuitBreaker.recordFailure(ElevenLabsCircuitBreaker.OperationType.CONNECT);
        }
        assertThat(circuitBreaker.getState(ElevenLabsCircuitBreaker.OperationType.CONNECT))
                .isEqualTo(ElevenLabsCircuitBreaker.State.OPEN);
        assertThat(circuitBreaker.allowRequest(ElevenLabsCircuitBreaker.OperationType.CONNECT)).isFalse();

        // SYNTHESIZE should be unaffected
        assertThat(circuitBreaker.getState(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE))
                .isEqualTo(ElevenLabsCircuitBreaker.State.CLOSED);
        assertThat(circuitBreaker.allowRequest(ElevenLabsCircuitBreaker.OperationType.SYNTHESIZE)).isTrue();
    }
}
