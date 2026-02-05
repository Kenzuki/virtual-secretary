package com.worksphere.secretary.telephony.config;

import com.worksphere.secretary.telephony.application.CallEscalationService;
import com.worksphere.secretary.telephony.domain.service.escalation.*;
import com.worksphere.secretary.telephony.infrastructure.twilio.TwilioCallManager;
import com.worksphere.secretary.telephony.repository.CallRepository;
import com.worksphere.secretary.telephony.repository.EscalationSessionRepository;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

import java.util.List;

/**
 * Configuration for call escalation functionality.
 * <p>
 * Provides beans for:
 * - Twilio call management
 * - Escalation strategies (transfer, voicemail, message, hangup)
 * - Escalation service orchestration
 */
@Configuration
@EnableResilientMethods
public class EscalationConfiguration {

    @Bean
    public TwilioCallManager twilioCallManager(TwilioProperties properties) {
        return new TwilioCallManager(properties);
    }

    @Bean
    public TransferToNumberStrategy transferToNumberStrategy(
            TwilioCallManager callManager,
            TwilioProperties properties,
            EscalationSessionRepository sessionRepo
    ) {
        return new TransferToNumberStrategy(callManager, properties, sessionRepo);
    }

    @Bean
    public VoicemailStrategy voicemailStrategy(
            TwilioCallManager callManager,
            TwilioProperties properties,
            EscalationSessionRepository sessionRepo
    ) {
        return new VoicemailStrategy(callManager, properties, sessionRepo);
    }

    @Bean
    public TakeMessageStrategy takeMessageStrategy(
            TwilioCallManager callManager,
            TwilioProperties properties,
            EscalationSessionRepository sessionRepo
    ) {
        return new TakeMessageStrategy(callManager, properties, sessionRepo);
    }

    @Bean
    public ImmediateHangupStrategy immediateHangupStrategy(TwilioCallManager callManager) {
        return new ImmediateHangupStrategy(callManager);
    }

    @Bean
    public CallEscalationService callEscalationService(
            CallRepository callRepository,
            TenantRepository tenantRepo,
            EscalationSessionRepository sessionRepo,
            List<EscalationStrategy> strategies
    ) {
        return new CallEscalationService(callRepository, tenantRepo, sessionRepo, strategies);
    }
}
