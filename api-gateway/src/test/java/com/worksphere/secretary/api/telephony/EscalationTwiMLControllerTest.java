package com.worksphere.secretary.api.telephony;

import com.worksphere.secretary.infrastructure.security.TestSecurityConfiguration;
import com.worksphere.secretary.telephony.application.CallEscalationService;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.domain.service.TwiMLGenerator;
import com.worksphere.secretary.telephony.infrastructure.security.TwilioSignatureValidator;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EscalationTwiMLController.class)
@ActiveProfiles("test")
@Import(TestSecurityConfiguration.class)
class EscalationTwiMLControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TwilioSignatureValidator signatureValidator;

    @MockitoBean
    private CallEscalationService escalationService;

    @MockitoBean
    private TenantRepository tenantRepository;

    @MockitoBean
    private TwilioProperties twilioProperties;

    @MockitoBean
    private TwiMLGenerator twimlGenerator;

    // --- /dial endpoint ---

    @Test
    void shouldReturnForbiddenWhenSignatureInvalidForDialEndpoint() throws Exception {
        UUID sessionId = UUID.randomUUID();
        when(signatureValidator.validate(any(), any(), any())).thenReturn(false);

        mockMvc.perform(post("/api/telephony/escalation/{sessionId}/dial", sessionId)
                        .param("CallSid", "CA12345678901234567890123456789012")
                        .header("X-Twilio-Signature", "invalid-signature"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldGenerateDialTwiMLWithValidSignature() throws Exception {
        UUID sessionId = UUID.randomUUID();
        when(signatureValidator.validate(any(), any(), any())).thenReturn(true);
        when(escalationService.getEscalationSession(sessionId)).thenReturn(java.util.Optional.empty());
        String errorTwiml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Response><Say>Error</Say></Response>";
        when(twimlGenerator.generateErrorResponse(any())).thenReturn(errorTwiml);

        mockMvc.perform(post("/api/telephony/escalation/{sessionId}/dial", sessionId)
                        .param("CallSid", "CA12345678901234567890123456789012"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/xml"));
    }

    // --- /completed endpoint ---

    @Test
    void shouldReturnForbiddenWhenSignatureInvalidForCompletedEndpoint() throws Exception {
        UUID sessionId = UUID.randomUUID();
        when(signatureValidator.validate(any(), any(), any())).thenReturn(false);

        mockMvc.perform(post("/api/telephony/escalation/{sessionId}/completed", sessionId)
                        .param("DialCallStatus", "no-answer")
                        .header("X-Twilio-Signature", "invalid-signature"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldHandleDialCompletedWithValidSignature() throws Exception {
        UUID sessionId = UUID.randomUUID();
        when(signatureValidator.validate(any(), any(), any())).thenReturn(true);

        mockMvc.perform(post("/api/telephony/escalation/{sessionId}/completed", sessionId)
                        .param("DialCallStatus", "completed"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/xml"));
    }

    // --- /recording-completed endpoint ---

    @Test
    void shouldReturnForbiddenWhenSignatureInvalidForRecordingCompletedEndpoint() throws Exception {
        UUID sessionId = UUID.randomUUID();
        when(signatureValidator.validate(any(), any(), any())).thenReturn(false);

        mockMvc.perform(post("/api/telephony/escalation/{sessionId}/recording-completed", sessionId)
                        .param("RecordingStatus", "completed")
                        .header("X-Twilio-Signature", "invalid-signature"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldHandleRecordingCompletedWithValidSignature() throws Exception {
        UUID sessionId = UUID.randomUUID();
        when(signatureValidator.validate(any(), any(), any())).thenReturn(true);

        mockMvc.perform(post("/api/telephony/escalation/{sessionId}/recording-completed", sessionId)
                        .param("RecordingStatus", "completed")
                        .param("RecordingUrl", "https://api.twilio.com/recordings/RE123"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/xml"));
    }
}
