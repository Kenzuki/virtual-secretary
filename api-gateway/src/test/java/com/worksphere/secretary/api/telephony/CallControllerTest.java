package com.worksphere.secretary.api.telephony;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.infrastructure.security.ApiKeyPrincipal;
import com.worksphere.secretary.telephony.api.dto.CallStatisticsResponse;
import com.worksphere.secretary.telephony.api.dto.PagedCallResponse;
import com.worksphere.secretary.telephony.api.mapper.CallMapper;
import com.worksphere.secretary.telephony.application.CallService;
import com.worksphere.secretary.telephony.api.dto.CallResponse;
import com.worksphere.secretary.telephony.domain.model.*;
import com.worksphere.secretary.infrastructure.security.TestSecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.*;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CallController.class)
@ActiveProfiles("test")
@Import(TestSecurityConfiguration.class)
class CallControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CallService callService;

    @MockitoBean
    private CallMapper callMapper;

    @MockitoBean
    private Authentication authentication;

    private final UUID tenantId = UUID.randomUUID();

    @Test
    @WithMockUser
    void shouldListCalls() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        Call call = createTestCall();
        Page<Call> page = new PageImpl<>(List.of(call), PageRequest.of(0, 20), 1);
        PagedCallResponse response = mock(PagedCallResponse.class);

        when(callService.getCallsPaginated(
                eq(tenantId),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
        )).thenReturn(page);
        when(callMapper.toPagedResponse(page)).thenReturn(response);

        // When/Then
        mockMvc.perform(get("/api/telephony/calls")
                        .param("page", "0")
                        .param("size", "20")
                        .principal(authentication))
                .andExpect(status().isOk());

        verify(callService).getCallsPaginated(
                eq(tenantId),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void shouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/telephony/calls"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    void shouldGetSingleCall() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        Call call = createTestCall();
        UUID callId = call.getId();
        CallService.CallWithTranscript callWithTranscript = new CallService.CallWithTranscript(call, null, null);

        when(callService.getCallWithTranscript(callId, tenantId)).thenReturn(Optional.of(callWithTranscript));
        when(callMapper.toResponseWithTranscript(eq(call), any())).thenReturn(mock(CallResponse.class));

        // When/Then
        mockMvc.perform(get("/api/telephony/calls/" + callId)
                        .principal(authentication))
                .andExpect(status().isOk());

        verify(callService).getCallWithTranscript(callId, tenantId);
    }

    @Test
    @WithMockUser
    void shouldReturnNotFoundWhenCallDoesNotExist() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        UUID callId = UUID.randomUUID();
        when(callService.getCallWithTranscript(callId, tenantId)).thenReturn(Optional.empty());

        // When/Then
        mockMvc.perform(get("/api/telephony/calls/" + callId)
                        .principal(authentication))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser
    void shouldGetRecordingUrl() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        UUID callId = UUID.randomUUID();
        String recordingUrl = "https://api.twilio.com/recordings/RE123";

        when(callService.getRecordingUrl(callId, tenantId))
                .thenReturn(Result.success(recordingUrl));

        // When/Then
        mockMvc.perform(get("/api/telephony/calls/" + callId + "/recording")
                        .principal(authentication))
                .andExpect(status().isOk());

        verify(callService).getRecordingUrl(callId, tenantId);
    }

    @Test
    @WithMockUser
    void shouldReturnNotFoundWhenRecordingDoesNotExist() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        UUID callId = UUID.randomUUID();

        when(callService.getRecordingUrl(callId, tenantId))
                .thenReturn(Result.failure("Call has no recording"));

        // When/Then
        mockMvc.perform(get("/api/telephony/calls/" + callId + "/recording")
                        .principal(authentication))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser
    void shouldDeleteRecording() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        UUID callId = UUID.randomUUID();

        when(callService.deleteRecording(callId, tenantId))
                .thenReturn(Result.success(null));

        // When/Then
        mockMvc.perform(delete("/api/telephony/calls/" + callId + "/recording")
                        .principal(authentication))
                .andExpect(status().isNoContent());

        verify(callService).deleteRecording(callId, tenantId);
    }

    @Test
    @WithMockUser
    void shouldReturnNotFoundWhenDeletingNonExistentRecording() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        UUID callId = UUID.randomUUID();

        when(callService.deleteRecording(callId, tenantId))
                .thenReturn(Result.failure("Call not found"));

        // When/Then
        mockMvc.perform(delete("/api/telephony/calls/" + callId + "/recording")
                        .principal(authentication))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser
    void shouldGetStatistics() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        CallStatistics stats = new CallStatistics(
                100L, 80L, 15L, 5L, 0L, 60L, 180.5, 14440, List.of()
        );
        CallStatisticsResponse response = mock(CallStatisticsResponse.class);

        when(callService.getStatistics(tenantId)).thenReturn(stats);
        when(callMapper.toStatisticsResponse(stats)).thenReturn(response);

        // When/Then
        mockMvc.perform(get("/api/telephony/calls/statistics")
                        .principal(authentication))
                .andExpect(status().isOk());

        verify(callService).getStatistics(tenantId);
    }

    @Test
    @WithMockUser
    void shouldFilterByStatus() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        Page<Call> page = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0);
        PagedCallResponse response = mock(PagedCallResponse.class);

        when(callService.getCallsPaginated(
                eq(tenantId),
                eq(Optional.of(CallStatus.COMPLETED)),
                any(),
                any(),
                any(),
                any(),
                any()
        )).thenReturn(page);
        when(callMapper.toPagedResponse(page)).thenReturn(response);

        // When/Then
        mockMvc.perform(get("/api/telephony/calls")
                        .param("status", "COMPLETED")
                        .principal(authentication))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser
    void shouldReturnBadRequestForInvalidStatus() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        // When/Then
        mockMvc.perform(get("/api/telephony/calls")
                        .param("status", "INVALID_STATUS")
                        .principal(authentication))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void shouldReturnBadRequestForInvalidUUID() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        // When/Then
        mockMvc.perform(get("/api/telephony/calls/invalid-uuid")
                        .principal(authentication))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser
    void shouldFilterByHasRecording() throws Exception {
        // Given
        ApiKeyPrincipal principal = new ApiKeyPrincipal("test-key", tenantId.toString(), "test-tenant");
        when(authentication.getPrincipal()).thenReturn(principal);

        Page<Call> page = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0);
        PagedCallResponse response = mock(PagedCallResponse.class);

        when(callService.getCallsPaginated(
                eq(tenantId),
                any(),
                any(),
                any(),
                any(),
                eq(Optional.of(true)),
                any()
        )).thenReturn(page);
        when(callMapper.toPagedResponse(page)).thenReturn(response);

        // When/Then
        mockMvc.perform(get("/api/telephony/calls")
                        .param("hasRecording", "true")
                        .principal(authentication))
                .andExpect(status().isOk());
    }

    @Test
    void shouldStreamRecordingWithValidToken() throws Exception {
        // No Bearer token needed — JWT in query param is the auth mechanism
        UUID callId = UUID.randomUUID();
        String token = "valid.jwt.token";
        byte[] audioBytes = new byte[]{1, 2, 3, 4, 5};

        when(callService.streamRecording(callId, token)).thenReturn(Result.success(audioBytes));

        mockMvc.perform(get("/api/telephony/calls/" + callId + "/recording/download")
                        .param("token", token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "audio/mpeg"))
                .andExpect(header().string("Cache-Control", "no-store, no-cache, must-revalidate"));

        verify(callService).streamRecording(callId, token);
    }

    @Test
    void shouldReturn403ForInvalidToken() throws Exception {
        UUID callId = UUID.randomUUID();
        String token = "expired.jwt.token";

        when(callService.streamRecording(callId, token))
                .thenReturn(Result.failure("Invalid or expired recording token"));

        mockMvc.perform(get("/api/telephony/calls/" + callId + "/recording/download")
                        .param("token", token))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturn404WhenRecordingNotFoundDuringDownload() throws Exception {
        UUID callId = UUID.randomUUID();
        String token = "valid.jwt.token";

        when(callService.streamRecording(callId, token))
                .thenReturn(Result.failure("Recording not found"));

        mockMvc.perform(get("/api/telephony/calls/" + callId + "/recording/download")
                        .param("token", token))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldAllowDownloadWithoutBearerToken() throws Exception {
        // Recording download endpoint is permitAll — no Authentication header needed
        UUID callId = UUID.randomUUID();
        String token = "valid.jwt.token";
        byte[] audioBytes = new byte[]{10, 20, 30};

        when(callService.streamRecording(callId, token)).thenReturn(Result.success(audioBytes));

        // Deliberately no .principal() or @WithMockUser
        mockMvc.perform(get("/api/telephony/calls/" + callId + "/recording/download")
                        .param("token", token))
                .andExpect(status().isOk());
    }

    private Call createTestCall() {
        return Call.initiate(
                tenantId,
                TwilioCallSid.of("CA12345678901234567890123456789012"),
                CallerId.of("+48123456789"),
                null,
                CallDirection.INBOUND
        );
    }
}
