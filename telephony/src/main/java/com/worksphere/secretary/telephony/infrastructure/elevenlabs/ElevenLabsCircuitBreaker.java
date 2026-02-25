package com.worksphere.secretary.telephony.infrastructure.elevenlabs;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Circuit breaker for ElevenLabs API operations.
 * Implements the circuit breaker pattern: CLOSED → OPEN → HALF_OPEN.
 * Tracks failures per operation type to prevent cascading failures.
 */
public class ElevenLabsCircuitBreaker {

    private static final Logger logger = LoggerFactory.getLogger(ElevenLabsCircuitBreaker.class);

    private final int failureThreshold;
    private final long recoveryTimeoutMs;

    private final ConcurrentHashMap<OperationType, CircuitState> circuits = new ConcurrentHashMap<>();

    public ElevenLabsCircuitBreaker() {
        this(5, 60_000);
    }

    ElevenLabsCircuitBreaker(int failureThreshold, long recoveryTimeoutMs) {
        this.failureThreshold = failureThreshold;
        this.recoveryTimeoutMs = recoveryTimeoutMs;
    }

    /**
     * Operation types that can be circuit-broken independently.
     */
    public enum OperationType {
        CONNECT,
        SYNTHESIZE
    }

    /**
     * Circuit breaker states.
     */
    public enum State {
        CLOSED,   // Normal operation
        OPEN,     // Blocking requests
        HALF_OPEN // Testing recovery
    }

    /**
     * Checks if a request for the given operation type is allowed.
     *
     * @param type Operation type
     * @return true if request should be allowed, false if blocked
     */
    public boolean allowRequest(OperationType type) {
        CircuitState circuit = circuits.computeIfAbsent(type, _ -> new CircuitState(failureThreshold, recoveryTimeoutMs));
        return circuit.allowRequest();
    }

    /**
     * Records a successful operation.
     *
     * @param type Operation type
     */
    public void recordSuccess(OperationType type) {
        CircuitState circuit = circuits.computeIfAbsent(type, _ -> new CircuitState(failureThreshold, recoveryTimeoutMs));
        circuit.recordSuccess();
    }

    /**
     * Records a failed operation.
     *
     * @param type Operation type
     */
    public void recordFailure(OperationType type) {
        CircuitState circuit = circuits.computeIfAbsent(type, _ -> new CircuitState(failureThreshold, recoveryTimeoutMs));
        circuit.recordFailure();
    }

    /**
     * Gets the current state of the circuit for the given operation type.
     *
     * @param type Operation type
     * @return Current state
     */
    public State getState(OperationType type) {
        CircuitState circuit = circuits.get(type);
        return circuit == null ? State.CLOSED : circuit.getState();
    }

    /**
     * State tracker for a single circuit.
     */
    private static class CircuitState {
        private final int failureThreshold;
        private final long recoveryTimeoutMs;
        private final AtomicReference<State> state = new AtomicReference<>(State.CLOSED);
        private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
        private final AtomicReference<Instant> openedAt = new AtomicReference<>();
        private final AtomicBoolean probeInFlight = new AtomicBoolean(false);

        CircuitState(int failureThreshold, long recoveryTimeoutMs) {
            this.failureThreshold = failureThreshold;
            this.recoveryTimeoutMs = recoveryTimeoutMs;
        }

        boolean allowRequest() {
            State currentState = state.get();

            if (currentState == State.CLOSED) {
                return true;
            }

            if (currentState == State.OPEN) {
                Instant opened = openedAt.get();
                if (opened != null && Instant.now().isAfter(opened.plusMillis(recoveryTimeoutMs))) {
                    // Transition to HALF_OPEN
                    if (state.compareAndSet(State.OPEN, State.HALF_OPEN)) {
                        logger.info("Circuit breaker transitioning from OPEN to HALF_OPEN");
                    }
                    // Fall through to HALF_OPEN handling below
                } else {
                    return false; // Still in OPEN state
                }
            }

            // HALF_OPEN: allow exactly ONE probe; reject all concurrent requests
            return probeInFlight.compareAndSet(false, true);
        }

        void recordSuccess() {
            State currentState = state.get();

            if (currentState == State.HALF_OPEN) {
                // Recovery successful, close the circuit
                if (state.compareAndSet(State.HALF_OPEN, State.CLOSED)) {
                    probeInFlight.set(false);
                    consecutiveFailures.set(0);
                    openedAt.set(null);
                    logger.info("Circuit breaker recovered: HALF_OPEN → CLOSED");
                }
            } else if (currentState == State.CLOSED) {
                // Reset failure counter on success
                consecutiveFailures.set(0);
            }
        }

        void recordFailure() {
            int failures = consecutiveFailures.incrementAndGet();

            State currentState = state.get();

            if (currentState == State.HALF_OPEN) {
                // Failed during recovery, reopen the circuit; reset probe slot for next attempt
                if (state.compareAndSet(State.HALF_OPEN, State.OPEN)) {
                    probeInFlight.set(false);
                    openedAt.set(Instant.now());
                    logger.warn("Circuit breaker recovery failed: HALF_OPEN → OPEN");
                }
            } else if (currentState == State.CLOSED && failures >= failureThreshold) {
                // Threshold exceeded, open the circuit
                if (state.compareAndSet(State.CLOSED, State.OPEN)) {
                    openedAt.set(Instant.now());
                    logger.warn("Circuit breaker opened after {} consecutive failures", failures);
                }
            }
        }

        State getState() {
            return state.get();
        }
    }
}
