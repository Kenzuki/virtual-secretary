package com.worksphere.secretary.telephony.infrastructure.piper;

import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.application.AudioBufferManager;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@DisplayName("Piper TTS Service Tests")
class PiperTextToSpeechServiceTest {

    private PiperTextToSpeechService service;
    private PiperRestClient piperRestClient;
    private AudioBufferManager audioBufferManager;
    private AudioFormatConverter audioFormatConverter;

    private static final String STREAM_SID = "MS-test-stream-001";
    private static final UUID CALL_ID = UUID.randomUUID();
    private static final String VOICE_ID = "pl_PL-darkman-medium";

    @BeforeEach
    void setUp() {
        piperRestClient = mock(PiperRestClient.class);
        audioBufferManager = mock(AudioBufferManager.class);
        audioFormatConverter = mock(AudioFormatConverter.class);

        service = new PiperTextToSpeechService(piperRestClient, audioBufferManager, audioFormatConverter);
    }

    @Test
    @DisplayName("startSession succeeds and enables synthesis")
    void testStartSession() {
        Result<Void> result = service.startSession(STREAM_SID, CALL_ID, VOICE_ID);

        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    @DisplayName("stopSession cleans up session")
    void testStopSession() {
        service.startSession(STREAM_SID, CALL_ID, VOICE_ID);

        Result<Void> result = service.stopSession(STREAM_SID);

        assertThat(result.isSuccess()).isTrue();
    }

    @Test
    @DisplayName("synthesizeSpeech fails without active session")
    void testSynthesizeWithoutSession() {
        Result<Void> result = service.synthesizeSpeech(STREAM_SID, "Hello");

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
    }

    @Test
    @DisplayName("synthesizeSpeech calls Piper, converts audio, and buffers chunks")
    void testSynthesizeSpeechSuccess() {
        // Given: active session
        service.startSession(STREAM_SID, CALL_ID, VOICE_ID);

        // Given: Piper returns WAV, converter returns 480 bytes of mulaw (3 chunks of 160)
        byte[] fakeWav = new byte[1000];
        byte[] fakeMulaw = new byte[480]; // 3 * 160 = 480 bytes = 3 chunks
        when(piperRestClient.synthesize("Cześć", VOICE_ID)).thenReturn(fakeWav);
        when(audioFormatConverter.wavToMulaw(fakeWav)).thenReturn(fakeMulaw);

        // When
        Result<Void> result = service.synthesizeSpeech(STREAM_SID, "Cześć");

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(piperRestClient).synthesize("Cześć", VOICE_ID);
        verify(audioFormatConverter).wavToMulaw(fakeWav);
        // 480 bytes / 160 = 3 chunks
        verify(audioBufferManager, times(3)).bufferOutgoing(any(AudioChunk.class));
    }

    @Test
    @DisplayName("synthesizeSpeech handles partial last chunk correctly")
    void testSynthesizePartialLastChunk() {
        service.startSession(STREAM_SID, CALL_ID, VOICE_ID);

        byte[] fakeWav = new byte[500];
        byte[] fakeMulaw = new byte[200]; // 160 + 40 = 2 chunks (last one is 40 bytes)
        when(piperRestClient.synthesize("test", VOICE_ID)).thenReturn(fakeWav);
        when(audioFormatConverter.wavToMulaw(fakeWav)).thenReturn(fakeMulaw);

        Result<Void> result = service.synthesizeSpeech(STREAM_SID, "test");

        assertThat(result.isSuccess()).isTrue();
        verify(audioBufferManager, times(2)).bufferOutgoing(any(AudioChunk.class));
    }

    @Test
    @DisplayName("synthesizeSpeech returns failure when Piper REST client throws")
    void testSynthesizePiperFailure() {
        service.startSession(STREAM_SID, CALL_ID, VOICE_ID);

        when(piperRestClient.synthesize(anyString(), anyString()))
                .thenThrow(new PiperRestClient.PiperSynthesisException("Connection refused"));

        Result<Void> result = service.synthesizeSpeech(STREAM_SID, "Hello");

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getError()).isPresent();
    }

    @Test
    @DisplayName("synthesizeSpeech returns failure when audio conversion fails")
    void testSynthesizeConversionFailure() {
        service.startSession(STREAM_SID, CALL_ID, VOICE_ID);

        byte[] fakeWav = new byte[100];
        when(piperRestClient.synthesize("test", VOICE_ID)).thenReturn(fakeWav);
        when(audioFormatConverter.wavToMulaw(fakeWav))
                .thenThrow(new AudioFormatConverter.AudioConversionException("Unsupported format"));

        Result<Void> result = service.synthesizeSpeech(STREAM_SID, "test");

        assertThat(result.isSuccess()).isFalse();
    }

    @Test
    @DisplayName("onAudioGenerated is a no-op for REST-based Piper")
    void testOnAudioGeneratedNoOp() {
        // Should not throw
        service.onAudioGenerated(STREAM_SID, _ -> {});
    }

    @Test
    @DisplayName("Session isolation - multiple streams independent")
    void testSessionIsolation() {
        String stream1 = "MS-stream-1";
        String stream2 = "MS-stream-2";

        service.startSession(stream1, UUID.randomUUID(), "voice1");
        service.startSession(stream2, UUID.randomUUID(), "voice2");

        // Stop stream1 should not affect stream2
        service.stopSession(stream1);

        // stream1 should fail, stream2 should still work (if we set up mocks)
        Result<Void> result1 = service.synthesizeSpeech(stream1, "test");
        assertThat(result1.isSuccess()).isFalse();

        byte[] fakeWav = new byte[100];
        byte[] fakeMulaw = new byte[160];
        when(piperRestClient.synthesize("test", "voice2")).thenReturn(fakeWav);
        when(audioFormatConverter.wavToMulaw(fakeWav)).thenReturn(fakeMulaw);

        Result<Void> result2 = service.synthesizeSpeech(stream2, "test");
        assertThat(result2.isSuccess()).isTrue();
    }
}
