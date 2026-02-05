package com.worksphere.secretary.telephony.domain.service.escalation;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.EscalationSession;
import com.worksphere.secretary.telephony.infrastructure.twilio.TwilioCallManager;
import com.worksphere.secretary.telephony.repository.EscalationSessionRepository;
import com.worksphere.secretary.tenant.domain.EscalationPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Strategy for escalating to voicemail.
 * <p>
 * Redirects the call to TwiML that plays a greeting and records a voicemail message.
 */
@Component
public class VoicemailStrategy implements EscalationStrategy {

    private static final Logger logger = LoggerFactory.getLogger(VoicemailStrategy.class);
    private static final int MAX_RECORDING_LENGTH_SECONDS = 120; // 2 minutes

    private final TwilioCallManager callManager;
    private final TwilioProperties twilioProperties;
    private final EscalationSessionRepository sessionRepository;

    public VoicemailStrategy(
            TwilioCallManager callManager,
            TwilioProperties twilioProperties,
            EscalationSessionRepository sessionRepository
    ) {
        this.callManager = Objects.requireNonNull(callManager);
        this.twilioProperties = Objects.requireNonNull(twilioProperties);
        this.sessionRepository = Objects.requireNonNull(sessionRepository);
    }

    @Override
    public Result<Void> execute(Call call, EscalationContext context) {
        logger.info("Executing voicemail strategy for call {}", call.getId());

        // Create escalation session
        EscalationSession session = EscalationSession.initiate(
                call.getId(),
                call.getTenantId(),
                EscalationPolicy.Strategy.VOICEMAIL,
                null // No target number for voicemail
        );
        session.markInProgress();
        sessionRepository.save(session);

        // Build TwiML URL
        String webhookBaseUrl = twilioProperties.webhookBaseUrl();
        String voicemailUrl = String.format("%s/api/telephony/escalation/%s/voicemail",
                webhookBaseUrl, session.getId());

        // Redirect call to voicemail TwiML
        String callSid = call.getTwilioCallSid().value();
        Result<Void> redirectResult = callManager.redirectCall(callSid, voicemailUrl);

        if (redirectResult.isFailure()) {
            logger.error("Failed to redirect call {} to voicemail URL: {}",
                    callSid, redirectResult.getError().orElse("Unknown"));
            session.fail(redirectResult.getError().orElse("Redirect failed"));
            sessionRepository.save(session);
            return redirectResult;
        }

        logger.info("Successfully initiated voicemail for call {}", call.getId());

        // Session will be marked as completed by the recording callback
        return Result.success(null);
    }

    @Override
    public EscalationPolicy.Strategy getStrategyType() {
        return EscalationPolicy.Strategy.VOICEMAIL;
    }
}
