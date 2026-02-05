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
 * Strategy for transferring calls to a phone number.
 * <p>
 * Redirects the call to TwiML that dials the configured transfer number.
 * Falls back to voicemail if the transfer target doesn't answer.
 */
@Component
public class TransferToNumberStrategy implements EscalationStrategy {

    private static final Logger logger = LoggerFactory.getLogger(TransferToNumberStrategy.class);

    private final TwilioCallManager callManager;
    private final TwilioProperties twilioProperties;
    private final EscalationSessionRepository sessionRepository;

    public TransferToNumberStrategy(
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
        logger.info("Executing transfer to number strategy for call {}", call.getId());

        String transferNumber = context.policy().getTransferNumber();

        // Validate transfer number
        if (transferNumber == null || transferNumber.isBlank()) {
            logger.error("Transfer number is not configured for escalation");
            return Result.failure("Transfer number not configured");
        }

        if (!callManager.isValidPhoneNumber(transferNumber)) {
            logger.error("Invalid transfer number: {}", transferNumber);
            return Result.failure("Invalid transfer number format");
        }

        // Create escalation session
        EscalationSession session = EscalationSession.initiate(
                call.getId(),
                call.getTenantId(),
                EscalationPolicy.Strategy.TRANSFER_TO_NUMBER,
                transferNumber
        );
        session.markInProgress();
        sessionRepository.save(session);

        // Build TwiML URLs
        String webhookBaseUrl = twilioProperties.webhookBaseUrl();
        String dialUrl = String.format("%s/api/telephony/escalation/%s/dial",
                webhookBaseUrl, session.getId());

        // Redirect call to dial TwiML
        String callSid = call.getTwilioCallSid().value();
        Result<Void> redirectResult = callManager.redirectCall(callSid, dialUrl);

        if (redirectResult.isFailure()) {
            logger.error("Failed to redirect call {} to dial URL: {}",
                    callSid, redirectResult.getError().orElse("Unknown"));
            session.fail(redirectResult.getError().orElse("Redirect failed"));
            sessionRepository.save(session);
            return redirectResult;
        }

        logger.info("Successfully initiated transfer for call {} to number {}",
                call.getId(), maskPhoneNumber(transferNumber));

        // Session will be marked as completed by the callback
        return Result.success(null);
    }

    @Override
    public EscalationPolicy.Strategy getStrategyType() {
        return EscalationPolicy.Strategy.TRANSFER_TO_NUMBER;
    }

    /**
     * Masks phone number for logging (shows only last 4 digits).
     */
    private String maskPhoneNumber(String number) {
        if (number == null || number.length() <= 4) {
            return "****";
        }
        return "****" + number.substring(number.length() - 4);
    }
}
