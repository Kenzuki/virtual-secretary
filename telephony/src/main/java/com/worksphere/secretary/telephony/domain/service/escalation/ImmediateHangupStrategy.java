package com.worksphere.secretary.telephony.domain.service.escalation;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.infrastructure.twilio.TwilioCallManager;
import com.worksphere.secretary.tenant.domain.EscalationPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Strategy for immediate call hangup.
 * <p>
 * Simply hangs up the call without any further interaction.
 * Used when escalation is disabled or as a last resort.
 */
@Component
public class ImmediateHangupStrategy implements EscalationStrategy {

    private static final Logger logger = LoggerFactory.getLogger(ImmediateHangupStrategy.class);

    private final TwilioCallManager callManager;

    public ImmediateHangupStrategy(TwilioCallManager callManager) {
        this.callManager = Objects.requireNonNull(callManager);
    }

    @Override
    public Result<Void> execute(Call call, EscalationContext context) {
        logger.info("Executing immediate hangup strategy for call {}", call.getId());

        String callSid = call.getTwilioCallSid().value();
        Result<Void> hangupResult = callManager.hangupCall(callSid);

        if (hangupResult.isFailure()) {
            logger.error("Failed to hang up call {}: {}",
                    callSid, hangupResult.getError().orElse("Unknown"));
            return hangupResult;
        }

        logger.info("Successfully hung up call {}", call.getId());
        return Result.success(null);
    }

    @Override
    public EscalationPolicy.Strategy getStrategyType() {
        return EscalationPolicy.Strategy.IMMEDIATE_HANGUP;
    }
}
