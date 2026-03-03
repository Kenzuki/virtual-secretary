package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.TTSProviderProperties;
import com.worksphere.secretary.telephony.domain.service.TextToSpeechService;
import com.worksphere.secretary.tenant.application.TenantService;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SpeechSynthesisService")
class SpeechSynthesisServiceTest {

    @Mock private TextToSpeechService textToSpeechService;
    @Mock private TenantService tenantService;
    @Mock private TTSProviderProperties properties;

    private SpeechSynthesisService service;

    private static final String STREAM_SID = "MZ-synthesis-test-stream";
    private static final UUID CALL_ID = UUID.randomUUID();
    private static final TenantId TENANT_ID = new TenantId(UUID.randomUUID());
    private static final String DEFAULT_VOICE = "default-voice-id";
    private static final String CUSTOM_VOICE = "custom-voice-id";

    @BeforeEach
    void setUp() {
        service = new SpeechSynthesisService(textToSpeechService, tenantService, properties);
        lenient().when(properties.defaultVoiceId()).thenReturn(DEFAULT_VOICE);
    }

    // ─── initializeForSession ─────────────────────────────────────────────────

    @Test
    @DisplayName("should use tenant-specific voice when tenant has a voice configured")
    void shouldUseCustomVoiceId_whenTenantHasVoiceConfigured() {
        TenantConfiguration tenant = mock(TenantConfiguration.class);
        when(tenant.getVoiceId()).thenReturn(CUSTOM_VOICE);
        when(tenantService.findById(TENANT_ID)).thenReturn(Optional.of(tenant));
        when(textToSpeechService.startSession(STREAM_SID, CALL_ID, CUSTOM_VOICE))
                .thenReturn(Result.success(null));

        Result<Void> result = service.initializeForSession(STREAM_SID, CALL_ID, TENANT_ID);

        assertThat(result.isSuccess()).isTrue();
        verify(textToSpeechService).startSession(STREAM_SID, CALL_ID, CUSTOM_VOICE);
    }

    @Test
    @DisplayName("should fall back to default voice when tenant voice is blank")
    void shouldUseDefaultVoiceId_whenTenantVoiceIsBlank() {
        TenantConfiguration tenant = mock(TenantConfiguration.class);
        when(tenant.getVoiceId()).thenReturn("");
        when(tenantService.findById(TENANT_ID)).thenReturn(Optional.of(tenant));
        when(textToSpeechService.startSession(STREAM_SID, CALL_ID, DEFAULT_VOICE))
                .thenReturn(Result.success(null));

        Result<Void> result = service.initializeForSession(STREAM_SID, CALL_ID, TENANT_ID);

        assertThat(result.isSuccess()).isTrue();
        verify(textToSpeechService).startSession(STREAM_SID, CALL_ID, DEFAULT_VOICE);
    }

    @Test
    @DisplayName("should fall back to default voice when tenant is not found")
    void shouldUseDefaultVoiceId_whenTenantNotFound() {
        when(tenantService.findById(TENANT_ID)).thenReturn(Optional.empty());
        when(textToSpeechService.startSession(STREAM_SID, CALL_ID, DEFAULT_VOICE))
                .thenReturn(Result.success(null));

        Result<Void> result = service.initializeForSession(STREAM_SID, CALL_ID, TENANT_ID);

        assertThat(result.isSuccess()).isTrue();
        verify(textToSpeechService).startSession(STREAM_SID, CALL_ID, DEFAULT_VOICE);
    }

    @Test
    @DisplayName("should propagate failure when TTS startSession fails")
    void shouldPropagateFailure_whenTtsStartSessionFails() {
        when(tenantService.findById(TENANT_ID)).thenReturn(Optional.empty());
        when(textToSpeechService.startSession(any(), any(), any()))
                .thenReturn(Result.failure("Connection refused"));

        Result<Void> result = service.initializeForSession(STREAM_SID, CALL_ID, TENANT_ID);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("Connection refused");
    }

    // ─── speak ────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("should delegate to TTS service when text is non-blank")
    void shouldDelegateToTextToSpeechService_whenTextIsNonBlank() {
        when(textToSpeechService.synthesizeSpeech(STREAM_SID, "Hello world"))
                .thenReturn(Result.success(null));

        Result<Void> result = service.speak(STREAM_SID, "Hello world");

        assertThat(result.isSuccess()).isTrue();
        verify(textToSpeechService).synthesizeSpeech(STREAM_SID, "Hello world");
    }

    @Test
    @DisplayName("should return success immediately without calling TTS when text is null")
    void shouldReturnSuccessImmediately_whenTextIsNull() {
        Result<Void> result = service.speak(STREAM_SID, null);

        assertThat(result.isSuccess()).isTrue();
        verifyNoInteractions(textToSpeechService);
    }

    @Test
    @DisplayName("should return success immediately without calling TTS when text is blank")
    void shouldReturnSuccessImmediately_whenTextIsBlank() {
        Result<Void> result = service.speak(STREAM_SID, "   ");

        assertThat(result.isSuccess()).isTrue();
        verifyNoInteractions(textToSpeechService);
    }

    @Test
    @DisplayName("should propagate failure when synthesizeSpeech fails")
    void shouldPropagateFailure_whenSynthesizeSpeechFails() {
        when(textToSpeechService.synthesizeSpeech(STREAM_SID, "Hello"))
                .thenReturn(Result.failure("TTS synthesis failed"));

        Result<Void> result = service.speak(STREAM_SID, "Hello");

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("TTS synthesis failed");
    }

    // ─── finalizeForSession ───────────────────────────────────────────────────

    @Test
    @DisplayName("should succeed when stopSession succeeds")
    void shouldSucceed_whenStopSessionSucceeds() {
        when(textToSpeechService.stopSession(STREAM_SID)).thenReturn(Result.success(null));

        Result<Void> result = service.finalizeForSession(STREAM_SID);

        assertThat(result.isSuccess()).isTrue();
        verify(textToSpeechService).stopSession(STREAM_SID);
    }

    @Test
    @DisplayName("should propagate failure when stopSession fails")
    void shouldPropagateFailure_whenStopSessionFails() {
        when(textToSpeechService.stopSession(STREAM_SID)).thenReturn(Result.failure("Disconnect failed"));

        Result<Void> result = service.finalizeForSession(STREAM_SID);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError()).isPresent().get().asString().contains("Disconnect failed");
    }
}
