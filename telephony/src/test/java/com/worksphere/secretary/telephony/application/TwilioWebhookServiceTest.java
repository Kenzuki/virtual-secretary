package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.conversation.application.ConversationApplicationService;
import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.CallDirection;
import com.worksphere.secretary.telephony.domain.model.TenantPhoneNumber;
import com.worksphere.secretary.telephony.domain.model.TwilioCallSid;
import com.worksphere.secretary.telephony.domain.service.TwiMLGenerator;
import com.worksphere.secretary.telephony.infrastructure.security.MediaStreamTokenService;
import com.worksphere.secretary.telephony.repository.TenantPhoneNumberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TwilioWebhookServiceTest {

    @Mock
    private CallService callService;

    @Mock
    private TwiMLGenerator twimlGenerator;

    @Mock
    private TwilioProperties twilioProperties;

    @Mock
    private ConversationApplicationService conversationService;

    @Mock
    private TenantPhoneNumberRepository tenantPhoneNumberRepository;

    @Mock
    private MediaStreamTokenService mediaStreamTokenService;

    private TwilioWebhookService service;

    private static final String CALL_SID = "CA12345678901234567890123456789012";
    private static final String FROM = "+48999111222";
    private static final String TO = "+48100200300";
    private static final UUID TENANT_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new TwilioWebhookService(
                callService,
                twimlGenerator,
                twilioProperties,
                conversationService,
                tenantPhoneNumberRepository,
                mediaStreamTokenService
        );
    }

    @Test
    void shouldRouteCallToCorrectTenantForKnownNumber() {
        // Given
        when(tenantPhoneNumberRepository.findTenantIdByActivePhoneNumber(TO))
                .thenReturn(Optional.of(TENANT_ID));

        Call call = Call.initiate(TENANT_ID, TwilioCallSid.of(CALL_SID), CallerId.of(FROM), null, CallDirection.INBOUND);
        when(callService.createIncomingCall(eq(TENANT_ID), any(TwilioCallSid.class), any(CallerId.class)))
                .thenReturn(call);

        Conversation conversation = mock(Conversation.class);
        when(conversation.getId()).thenReturn(UUID.randomUUID());
        when(conversationService.startConversation(eq(TENANT_ID), any(CallerId.class)))
                .thenReturn(conversation);
        when(callService.linkConversation(any(), any())).thenReturn(Result.success(null));

        TwilioProperties.MediaStreaming mediaStreaming = new TwilioProperties.MediaStreaming(false, 1000, 20, true, "changeme-replace-in-production", 300);
        when(twilioProperties.mediaStreaming()).thenReturn(mediaStreaming);
        when(twimlGenerator.generateIncomingCallResponse(any(), any())).thenReturn("<Response/>");
        when(twilioProperties.getStatusCallbackUrl()).thenReturn("https://example.com/status");

        Map<String, String> params = Map.of("CallSid", CALL_SID, "From", FROM, "To", TO);

        // When
        Result<String> result = service.handleIncomingCall(params);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(callService).createIncomingCall(eq(TENANT_ID), any(TwilioCallSid.class), any(CallerId.class));
        verify(conversationService).startConversation(eq(TENANT_ID), any(CallerId.class));
    }

    @Test
    void shouldRejectCallToUnknownNumber() {
        // Given
        when(tenantPhoneNumberRepository.findTenantIdByActivePhoneNumber(TO))
                .thenReturn(Optional.empty());
        when(twimlGenerator.generateErrorResponse("Przepraszamy, ten numer nie jest obsługiwany."))
                .thenReturn("<Response><Say>Przepraszamy</Say><Hangup/></Response>");

        Map<String, String> params = Map.of("CallSid", CALL_SID, "From", FROM, "To", TO);

        // When
        Result<String> result = service.handleIncomingCall(params);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue().orElse("")).contains("Hangup");
        verify(callService, never()).createIncomingCall(any(), any(), any());
        verify(conversationService, never()).startConversation(any(), any());
    }

    @Test
    void shouldRejectCallToInactiveNumber() {
        // Given — repository returns empty because number is inactive
        when(tenantPhoneNumberRepository.findTenantIdByActivePhoneNumber(TO))
                .thenReturn(Optional.empty());
        when(twimlGenerator.generateErrorResponse(any()))
                .thenReturn("<Response><Hangup/></Response>");

        Map<String, String> params = Map.of("CallSid", CALL_SID, "From", FROM, "To", TO);

        // When
        Result<String> result = service.handleIncomingCall(params);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(callService, never()).createIncomingCall(any(), any(), any());
    }

    @Test
    void shouldHandleNullToParamGracefully() {
        // Given — no "To" key at all; the repository should never be called
        when(twimlGenerator.generateErrorResponse(any()))
                .thenReturn("<Response><Hangup/></Response>");

        Map<String, String> params = Map.of("CallSid", CALL_SID, "From", FROM);

        // When
        Result<String> result = service.handleIncomingCall(params);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(tenantPhoneNumberRepository, never()).findTenantIdByActivePhoneNumber(any());
        verify(callService, never()).createIncomingCall(any(), any(), any());
    }

    @Test
    void shouldRouteCallToTenantByApplicationSid() {
        // Given — Twilio Client SDK call: To is empty, ApplicationSid is set
        String applicationSid = "AP1b0fa30fdce72e900585a8b539f769bc";
        TenantPhoneNumber phoneNumber = TenantPhoneNumber.register(TENANT_ID, TO, "test");

        when(tenantPhoneNumberRepository.findActiveByApplicationSid(applicationSid))
                .thenReturn(Optional.of(phoneNumber));

        Call call = Call.initiate(TENANT_ID, TwilioCallSid.of(CALL_SID), CallerId.of("client:Anonymous"), null, CallDirection.INBOUND);
        when(callService.createIncomingCall(eq(TENANT_ID), any(TwilioCallSid.class), any(CallerId.class)))
                .thenReturn(call);

        Conversation conversation = mock(Conversation.class);
        when(conversation.getId()).thenReturn(UUID.randomUUID());
        when(conversationService.startConversation(eq(TENANT_ID), any(CallerId.class)))
                .thenReturn(conversation);
        when(callService.linkConversation(any(), any())).thenReturn(Result.success(null));

        TwilioProperties.MediaStreaming mediaStreaming = new TwilioProperties.MediaStreaming(false, 1000, 20, true, "changeme-replace-in-production", 300);
        when(twilioProperties.mediaStreaming()).thenReturn(mediaStreaming);
        when(twimlGenerator.generateIncomingCallResponse(any(), any())).thenReturn("<Response/>");
        when(twilioProperties.getStatusCallbackUrl()).thenReturn("https://example.com/status");

        Map<String, String> params = new HashMap<>();
        params.put("CallSid", CALL_SID);
        params.put("From", "client:Anonymous");
        params.put("ApplicationSid", applicationSid);
        // "To" intentionally absent (Twilio Client calls send no To)

        // When
        Result<String> result = service.handleIncomingCall(params);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(tenantPhoneNumberRepository).findActiveByApplicationSid(applicationSid);
        verify(callService).createIncomingCall(eq(TENANT_ID), any(TwilioCallSid.class), any(CallerId.class));
        verify(conversationService).startConversation(eq(TENANT_ID), any(CallerId.class));
    }

    @Test
    void shouldRejectCallWithNoToAndUnknownApplicationSid() {
        // Given — To is empty and ApplicationSid is not registered
        String applicationSid = "APunknown00000000000000000000000000";

        when(tenantPhoneNumberRepository.findActiveByApplicationSid(applicationSid))
                .thenReturn(Optional.empty());
        when(twimlGenerator.generateErrorResponse("Przepraszamy, ten numer nie jest obsługiwany."))
                .thenReturn("<Response><Say>Przepraszamy</Say><Hangup/></Response>");

        Map<String, String> params = new HashMap<>();
        params.put("CallSid", CALL_SID);
        params.put("From", "client:Anonymous");
        params.put("ApplicationSid", applicationSid);

        // When
        Result<String> result = service.handleIncomingCall(params);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue().orElse("")).contains("Hangup");
        verify(callService, never()).createIncomingCall(any(), any(), any());
        verify(conversationService, never()).startConversation(any(), any());
    }
}
