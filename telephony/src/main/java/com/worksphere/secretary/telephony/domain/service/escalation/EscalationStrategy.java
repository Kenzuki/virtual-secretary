package com.worksphere.secretary.telephony.domain.service.escalation;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.tenant.domain.EscalationPolicy;

import java.util.Map;

/**
 * Strategy interface for handling call escalations.
 * <p>
 * Implementations define how to escalate a call based on the configured policy
 * (e.g., transfer to number, voicemail, take message, or immediate hangup).
 */
public interface EscalationStrategy {

    /**
     * Executes the escalation strategy for a given call.
     *
     * @param call the call to escalate
     * @param context escalation context containing configuration and metadata
     * @return Result with void on success, or failure message
     */
    Result<Void> execute(Call call, EscalationContext context);

    /**
     * Gets the strategy type this implementation handles.
     *
     * @return the escalation policy strategy
     */
    EscalationPolicy.Strategy getStrategyType();

    /**
     * Context object containing escalation configuration and metadata.
     */
    record EscalationContext(
            EscalationPolicy policy,
            Map<String, Object> metadata
    ) {
        public EscalationContext {
            if (policy == null) {
                throw new IllegalArgumentException("Escalation policy cannot be null");
            }
            if (metadata == null) {
                metadata = Map.of();
            }
        }
    }
}
