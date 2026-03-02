package com.worksphere.secretary.telephony.infrastructure.agentcli;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.AgentCliSTTProperties;
import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import com.worksphere.secretary.telephony.domain.model.TranscriptSegment;
import com.worksphere.secretary.telephony.domain.service.SpeechToTextService;
import com.worksphere.secretary.telephony.infrastructure.whisper.MulawToWavConverter;
import com.worksphere.secretary.telephony.infrastructure.whisper.SilenceDetectingAudioBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.annotation.PreDestroy;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Speech-to-Text service backed by agent-cli's WebSocket streaming endpoint
 * ({@code /v1/audio/transcriptions/stream}). Uses client-side silence detection
 * via {@link SilenceDetectingAudioBuffer} to segment utterances, then sends each
 * utterance over a per-utterance WebSocket connection followed by an EOS signal.
 *
 * <p>Audio flow per utterance: mu-law 8kHz buffered → silence boundary detected →
 * PCM16 16kHz → binary WS frames → EOS signal → JSON transcript response → close WS.
 */
public class AgentCliStreamingSpeechToTextService implements SpeechToTextService {

    private static final Logger logger = LoggerFactory.getLogger(AgentCliStreamingSpeechToTextService.class);

    /** End-of-stream signal that agent-cli requires to finalize transcription. */
    static final byte[] EOS_SIGNAL = {0x45, 0x4F, 0x53};

    // --- Nested types ---

    @FunctionalInterface
    interface WebSocketFactory {
        CompletableFuture<WebSocket> connect(URI uri, WebSocket.Listener listener);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AgentCliTranscriptMessage(
            @JsonProperty("type")     String type,
            @JsonProperty("text")     String text,
            @JsonProperty("is_final") boolean isFinal,
            @JsonProperty("language") String language,
            @JsonProperty("duration") Double duration
    ) {}

    // --- Fields ---

    private final AgentCliSTTProperties props;
    private final MulawToWavConverter converter;
    private final ObjectMapper objectMapper;
    private final WebSocketFactory wsFactory;
    private final ConcurrentHashMap<String, StreamSession> sessions = new ConcurrentHashMap<>();
    private final HttpClient httpClient;

    // --- Constructors ---

    public AgentCliStreamingSpeechToTextService(
            AgentCliSTTProperties props,
            MulawToWavConverter converter,
            ObjectMapper objectMapper) {
        this.props = props;
        this.converter = converter;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(props.connectTimeout())
                .build();
        this.wsFactory = (uri, listener) -> httpClient.newWebSocketBuilder().buildAsync(uri, listener);
    }

    AgentCliStreamingSpeechToTextService(
            AgentCliSTTProperties props,
            MulawToWavConverter converter,
            ObjectMapper objectMapper,
            WebSocketFactory wsFactory) {
        this.props = props;
        this.converter = converter;
        this.objectMapper = objectMapper;
        this.httpClient = null;
        this.wsFactory = wsFactory;
    }

    @PreDestroy
    public void close() {
        if (httpClient != null) {
            httpClient.close();
        }
    }

    // --- SpeechToTextService ---

    @Override
    public Result<Void> startSession(String streamSid, UUID callId) {
        logger.info("Starting agent-cli STT session for stream={}, callId={}", streamSid, callId);
        try {
            var sd = props.silenceDetection();
            StreamSession session = new StreamSession(callId);
            session.buffer = new SilenceDetectingAudioBuffer(
                    sd.silenceThresholdMs(),
                    sd.minUtteranceDurationMs(),
                    sd.maxBufferDurationMs(),
                    sd.silenceAmplitudeThreshold(),
                    mulawAudio -> transcribeUtterance(streamSid, session, mulawAudio)
            );
            sessions.put(streamSid, session);
            logger.debug("agent-cli session created for stream={} (client-side VAD)", streamSid);
            return Result.success(null);
        } catch (Exception e) {
            logger.error("Failed to start agent-cli session for stream={}", streamSid, e);
            return Result.failure("Failed to start agent-cli STT session: " + e.getMessage(), e);
        }
    }

    @Override
    public void onTranscriptSegment(String streamSid, Consumer<TranscriptSegment> callback) {
        StreamSession session = sessions.get(streamSid);
        if (session == null) {
            logger.warn("Cannot register callback: no session for stream={}", streamSid);
            return;
        }
        session.callback = callback;
    }

    @Override
    public Result<Void> processAudioChunk(AudioChunk chunk) {
        StreamSession session = sessions.get(chunk.streamSid());
        if (session == null) {
            logger.warn("No active session for stream={}, skipping audio chunk", chunk.streamSid());
            return Result.failure("No active agent-cli STT session for stream: " + chunk.streamSid());
        }
        try {
            session.buffer.addChunk(chunk.audioData(), chunk.timestamp());
            return Result.success(null);
        } catch (Exception e) {
            logger.error("Error buffering audio for stream={}", chunk.streamSid(), e);
            return Result.failure("Failed to buffer audio chunk: " + e.getMessage(), e);
        }
    }

    @Override
    public Result<String> stopSession(String streamSid) {
        logger.info("Stopping agent-cli STT session for stream={}", streamSid);
        StreamSession session = sessions.remove(streamSid);
        if (session == null) {
            return Result.success("");
        }
        try {
            // Flush remaining audio in the buffer
            byte[] remaining = session.buffer.flush();
            if (remaining.length > 0) {
                transcribeUtterance(streamSid, session, remaining);
            }

            String transcript;
            synchronized (session.transcript) {
                transcript = session.transcript.toString().trim();
            }
            logger.info("agent-cli session stopped for stream={}. Transcript: {} chars",
                    streamSid, transcript.length());
            return Result.success(transcript);
        } catch (Exception e) {
            logger.error("Error stopping agent-cli session for stream={}", streamSid, e);
            return Result.failure("Failed to stop STT session: " + e.getMessage(), e);
        }
    }

    // --- Per-utterance transcription ---

    private void transcribeUtterance(String streamSid, StreamSession session, byte[] mulawAudio) {
        logger.debug("Transcribing utterance for stream={}, {} mu-law bytes", streamSid, mulawAudio.length);
        try {
            byte[] pcm16 = converter.mulawToPcm16(mulawAudio);
            URI uri = URI.create(props.buildWebSocketUrl());

            CountDownLatch finalLatch = new CountDownLatch(1);
            StringBuilder utteranceText = new StringBuilder();

            WebSocket ws = wsFactory.connect(uri, new WebSocket.Listener() {
                private final StringBuilder fragmentBuffer = new StringBuilder();

                @Override
                public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                    fragmentBuffer.append(data);
                    if (last) {
                        String message = fragmentBuffer.toString();
                        fragmentBuffer.setLength(0);
                        handleMessage(message);
                    }
                    webSocket.request(1);
                    return null;
                }

                @Override
                public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                    logger.debug("Utterance WS closed for stream={}: status={}", streamSid, statusCode);
                    finalLatch.countDown();
                    return null;
                }

                @Override
                public void onError(WebSocket webSocket, Throwable error) {
                    logger.error("Utterance WS error for stream={}", streamSid, error);
                    finalLatch.countDown();
                }

                private void handleMessage(String json) {
                    try {
                        AgentCliTranscriptMessage msg = objectMapper.readValue(json, AgentCliTranscriptMessage.class);
                        if (msg.isFinal()) {
                            String text = msg.text() != null ? msg.text() : "";
                            utteranceText.append(text);
                            finalLatch.countDown();
                        }
                    } catch (Exception e) {
                        logger.error("Failed to parse agent-cli message for stream={}: {}", streamSid, json, e);
                    }
                }
            }).get(props.connectTimeout().toMillis(), TimeUnit.MILLISECONDS);

            // Send PCM16 audio
            ws.sendBinary(ByteBuffer.wrap(pcm16), true).get(props.connectTimeout().toMillis(), TimeUnit.MILLISECONDS);

            // Send EOS signal
            ws.sendBinary(ByteBuffer.wrap(EOS_SIGNAL), true).get(props.connectTimeout().toMillis(), TimeUnit.MILLISECONDS);

            // Wait for final transcript
            boolean received = finalLatch.await(props.stopDrainTimeout().toMillis(), TimeUnit.MILLISECONDS);
            if (!received) {
                logger.warn("Timeout waiting for final transcript for stream={}", streamSid);
            }

            // Close WebSocket
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "done");

            String text = utteranceText.toString();
            if (!text.isBlank()) {
                long seq = session.sequenceCounter.incrementAndGet();
                synchronized (session.transcript) {
                    session.transcript.append(text).append(" ");
                }
                Consumer<TranscriptSegment> cb = session.callback;
                if (cb != null) {
                    cb.accept(TranscriptSegment.finalSegment(text, 1.0, seq));
                }
                logger.debug("Utterance transcribed for stream={}: '{}'", streamSid, text);
            } else {
                logger.debug("Empty utterance result for stream={}", streamSid);
            }

        } catch (Exception e) {
            logger.error("Failed to transcribe utterance for stream={}", streamSid, e);
        }
    }

    // --- Inner classes ---

    static class StreamSession {
        final UUID callId;
        volatile SilenceDetectingAudioBuffer buffer;
        volatile Consumer<TranscriptSegment> callback;
        final StringBuilder transcript = new StringBuilder();
        final AtomicLong sequenceCounter = new AtomicLong(0);

        StreamSession(UUID callId) {
            this.callId = callId;
        }
    }
}
