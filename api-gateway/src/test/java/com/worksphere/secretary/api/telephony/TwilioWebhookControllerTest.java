package com.worksphere.secretary.api.telephony;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.infrastructure.security.TestSecurityConfiguration;
import com.worksphere.secretary.telephony.application.TwilioWebhookService;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.infrastructure.security.TwilioSignatureValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TwilioWebhookController.class)
@ActiveProfiles("test")
@Import(TestSecurityConfiguration.class)
class TwilioWebhookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TwilioWebhookService webhookService;

    @MockitoBean
    private TwilioSignatureValidator signatureValidator;

    @MockitoBean
    private TwilioProperties twilioProperties;

    @Test
    void shouldHandleIncomingCallAndReturnTwiML() throws Exception {
        // Given
        when(signatureValidator.validate(any(), any(), any())).thenReturn(true);
        String twiml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Response><Connect><Stream url=\"wss://test.com\"/></Connect></Response>";
        when(webhookService.handleIncomingCall(any())).thenReturn(Result.success(twiml));

        // When/Then
        mockMvc.perform(post("/api/telephony/webhooks/incoming-call")
                        .param("CallSid", "CA12345678901234567890123456789012")
                        .param("From", "+48123456789")
                        .param("To", "+48987654321"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/xml"));
    }

    @Test
    void shouldReturnErrorTwiMLWhenIncomingCallFails() throws Exception {
        // Given
        when(signatureValidator.validate(any(), any(), any())).thenReturn(true);
        when(webhookService.handleIncomingCall(any())).thenReturn(Result.failure("Call processing failed"));

        // When/Then
        mockMvc.perform(post("/api/telephony/webhooks/incoming-call")
                        .param("CallSid", "CA12345678901234567890123456789012")
                        .param("From", "+48123456789")
                        .param("To", "+48987654321"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/xml"));
    }

    @Test
    void shouldReturnForbiddenWhenSignatureInvalid() throws Exception {
        // Given
        when(twilioProperties.enableSignatureValidation()).thenReturn(true);
        when(signatureValidator.validate(any(), any(), any())).thenReturn(false);

        // When/Then
        mockMvc.perform(post("/api/telephony/webhooks/incoming-call")
                        .param("CallSid", "CA12345678901234567890123456789012")
                        .param("From", "+48123456789")
                        .param("To", "+48987654321")
                        .header("X-Twilio-Signature", "invalid-signature"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldHandleStatusCallback() throws Exception {
        // Given
        when(twilioProperties.enableSignatureValidation()).thenReturn(false);

        // When/Then
        mockMvc.perform(post("/api/telephony/webhooks/status")
                        .param("CallSid", "CA12345678901234567890123456789012")
                        .param("CallStatus", "completed"))
                .andExpect(status().isOk());
    }

    @Test
    void shouldReturnForbiddenForStatusCallbackWithInvalidSignature() throws Exception {
        // Given
        when(twilioProperties.enableSignatureValidation()).thenReturn(true);
        when(signatureValidator.validate(any(), any(), any())).thenReturn(false);

        // When/Then
        mockMvc.perform(post("/api/telephony/webhooks/status")
                        .param("CallSid", "CA12345678901234567890123456789012")
                        .param("CallStatus", "completed")
                        .header("X-Twilio-Signature", "invalid-signature"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldHandleRecordingStatusCallback() throws Exception {
        // Given
        when(twilioProperties.enableSignatureValidation()).thenReturn(false);

        // When/Then
        mockMvc.perform(post("/api/telephony/webhooks/recording-status")
                        .param("CallSid", "CA12345678901234567890123456789012")
                        .param("RecordingSid", "RE12345678901234567890123456789012")
                        .param("RecordingUrl", "https://api.twilio.com/recordings/RE123"))
                .andExpect(status().isOk());
    }

    @Test
    void shouldReturnHealthStatus() throws Exception {
        // Given
        when(twilioProperties.enableSignatureValidation()).thenReturn(false);

        // When/Then
        mockMvc.perform(get("/api/telephony/webhooks/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("healthy"))
                .andExpect(jsonPath("$.service").value("twilio-webhooks"));
    }
}
