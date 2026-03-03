package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.EscalationSession;
import com.worksphere.secretary.telephony.domain.service.escalation.EscalationStrategy;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.EscalationSessionRepository;
import com.worksphere.secretary.tenant.domain.EscalationPolicy;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Application service for orchestrating call escalations.
 * <p>
 * Manages the process of escalating calls to human agents based on the tenant's
 * configured escalation policy. Coordinates with strategy implementations to
 * execute the appropriate escalation action (transfer, voicemail, message, hangup).
 */
@Service
public class CallEscalationService {

    private static final Logger logger = LoggerFactory.getLogger(CallEscalationService.class);

    private final CallRepository callRepository;
    private final TenantRepository tenantRepository;
    private final EscalationSessionRepository sessionRepository;
    private final Map<EscalationPolicy.Strategy, EscalationStrategy> strategies;

    public CallEscalationService(
            CallRepository callRepository,
            TenantRepository tenantRepository,
            EscalationSessionRepository sessionRepository,
            List<EscalationStrategy> strategyList
    ) {
        this.callRepository = Objects.requireNonNull(callRepository);
        this.tenantRepository = Objects.requireNonNull(tenantRepository);
        this.sessionRepository = Objects.requireNonNull(sessionRepository);

        // Build strategy map from list
        this.strategies = strategyList.stream()
                .collect(java.util.stream.Collectors.toMap(
                        EscalationStrategy::getStrategyType,
                        s -> s
                ));

        logger.info("Initialized CallEscalationService with {} strategies: {}",
                strategies.size(), strategies.keySet());
    }

    /**
     * Executes escalation for a call.
     * <p>
     * Flow:
     * 1. Fetch call from repository
     * 2. Fetch tenant configuration and escalation policy
     * 3. Select appropriate strategy
     * 4. Execute strategy
     * 5. Save escalation session for audit
     *
     * @param callId the call ID
     * @param tenantId the tenant ID
     * @param context additional context (metadata from conversation)
     * @return Result with void on success, or failure message
     */
    @Transactional
    public Result<Void> executeEscalation(UUID callId, UUID tenantId, Map<String, Object> context) {
        Objects.requireNonNull(callId, "Call ID cannot be null");
        Objects.requireNonNull(tenantId, "Tenant ID cannot be null");

        logger.info("Executing escalation for call {} (tenant: {})", callId, tenantId);

        // 1. Fetch call
        Optional<Call> callOpt = callRepository.findById(callId);
        if (callOpt.isEmpty()) {
            logger.error("Call not found: {}", callId);
            return Result.failure("Call not found: " + callId);
        }
        Call call = callOpt.get();

        if (!call.getTenantId().equals(tenantId)) {
            logger.error("Call {} does not belong to tenant {}", callId, tenantId);
            return Result.failure("Call does not belong to tenant");
        }

        if (call.isTerminal()) {
            logger.warn("Call {} is already in terminal state: {}", callId, call.getStatus());
            return Result.failure("Call is already terminated");
        }

        // 2. Fetch tenant configuration and escalation policy
        Optional<TenantConfiguration> tenantOpt = tenantRepository.findById(tenantId);
        if (tenantOpt.isEmpty()) {
            logger.error("Tenant not found: {}", tenantId);
            return Result.failure("Tenant not found: " + tenantId);
        }
        TenantConfiguration tenant = tenantOpt.get();

        EscalationPolicy policy = tenant.getEscalationPolicy();

        if (policy == null || !policy.isEnabled()) {
            logger.warn("Escalation policy is not enabled for tenant {}, using IMMEDIATE_HANGUP", tenantId);
            policy = EscalationPolicy.disabled();
        }

        // 3. Select strategy
        EscalationStrategy strategy = strategies.get(policy.getStrategy());

        if (strategy == null) {
            logger.error("No strategy found for policy: {}", policy.getStrategy());

            // Fallback to hangup strategy
            strategy = strategies.get(EscalationPolicy.Strategy.IMMEDIATE_HANGUP);

            if (strategy == null) {
                return Result.failure("No escalation strategy available");
            }

            logger.warn("Falling back to IMMEDIATE_HANGUP strategy");
        }

        logger.info("Using {} strategy for call {}", policy.getStrategy(), callId);

        // 4. Execute strategy
        EscalationStrategy.EscalationContext escalationContext =
                new EscalationStrategy.EscalationContext(policy, context != null ? context : Map.of());

        Result<Void> executionResult = strategy.execute(call, escalationContext);

        if (executionResult.isFailure()) {
            logger.error("Escalation strategy execution failed for call {}: {}",
                    callId, executionResult.getError().orElse("Unknown"));
            return executionResult;
        }

        logger.info("Successfully executed escalation for call {}", callId);
        return Result.success(null);
    }

    /**
     * Gets the escalation session for a call if it exists.
     *
     * @param callId the call ID
     * @return Optional containing the escalation session
     */
    public Optional<EscalationSession> getEscalationSessionByCallId(UUID callId) {
        return sessionRepository.findByCallId(callId);
    }

    /**
     * Gets an escalation session by its ID.
     *
     * @param sessionId the escalation session ID
     * @return Optional containing the escalation session
     */
    public Optional<EscalationSession> getEscalationSession(UUID sessionId) {
        return sessionRepository.findById(sessionId);
    }

    /**
     * Completes an escalation session with a recording URL.
     * <p>
     * Called by webhook callbacks when recording is complete.
     *
     * @param sessionId the escalation session ID
     * @param recordingUrl the recording URL (can be null)
     * @return Result with void on success
     */
    @Transactional
    public Result<Void> completeEscalationSession(UUID sessionId, String recordingUrl) {
        logger.info("Completing escalation session {}", sessionId);

        Optional<EscalationSession> sessionOpt = sessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) {
            logger.error("Escalation session not found: {}", sessionId);
            return Result.failure("Escalation session not found: " + sessionId);
        }
        EscalationSession session = sessionOpt.get();

        if (session.isTerminal()) {
            logger.warn("Escalation session {} is already terminal", sessionId);
            return Result.success(null);
        }

        session.complete(recordingUrl);
        sessionRepository.save(session);

        logger.info("Escalation session {} completed successfully", sessionId);
        return Result.success(null);
    }

    /**
     * Marks an escalation session as failed.
     *
     * @param sessionId the escalation session ID
     * @param reason the failure reason
     * @return Result with void on success
     */
    @Transactional
    public Result<Void> failEscalationSession(UUID sessionId, String reason) {
        logger.info("Failing escalation session {} with reason: {}", sessionId, reason);

        Optional<EscalationSession> sessionOpt = sessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) {
            logger.error("Escalation session not found: {}", sessionId);
            return Result.failure("Escalation session not found: " + sessionId);
        }
        EscalationSession session = sessionOpt.get();

        if (session.isTerminal()) {
            logger.warn("Escalation session {} is already terminal", sessionId);
            return Result.success(null);
        }

        session.fail(reason);
        sessionRepository.save(session);

        logger.info("Escalation session {} marked as failed", sessionId);
        return Result.success(null);
    }
}
