package com.worksphere.secretary.api.telephony;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.application.CallService;
import com.worksphere.secretary.telephony.application.MediaStreamService;
import com.worksphere.secretary.telephony.infrastructure.security.MediaStreamTokenService;
import com.worksphere.secretary.telephony.domain.model.Call;
import com.worksphere.secretary.telephony.domain.model.CallDirection;
import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.TwilioCallSid;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TwilioMediaStreamHandlerTest {

    @Mock
    private WebSocketSession session;

    @Mock
    private MediaStreamService mediaStreamService;

    @Mock
    private CallService callService;

    @Mock
    private MediaStreamTokenService mediaStreamTokenService;

    private TwilioMediaStreamHandler handler;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        handler = new TwilioMediaStreamHandler(mediaStreamService, callService, objectMapper, mediaStreamTokenService);
    }

    @Test
    void shouldLogWhenConnectionEstablished() {
        // Given
        when(session.getId()).thenReturn("test-session-id");

        // When
        handler.afterConnectionEstablished(session);

        // Then - no exception thrown, session ID logged
        verify(session).getId();
    }

    @Test
    void shouldHandleConnectedEvent() {
        // Given
        String connectedMessage = """
                {
                    "event": "connected",
                    "protocol": "Call",
                    "version": "1.0"
                }
                """;

        // When
        handler.handleTextMessage(session, new TextMessage(connectedMessage));

        // Then - connected event only logs, no service calls
        verifyNoInteractions(mediaStreamService);
        verifyNoInteractions(callService);
    }

    @Test
    void shouldHandleStartEvent() {
        // Given
        String streamSid = "MZ12345678901234567890123456789012";
        String twilioCallSid = "CA12345678901234567890123456789012";
        UUID callId = UUID.randomUUID();

        Call call = Call.initiate(
                UUID.randomUUID(),
                TwilioCallSid.of(twilioCallSid),
                CallerId.of("+48123456789"),
                null,
                CallDirection.INBOUND
        );

        MediaStreamSession streamSession = MediaStreamSession.start(callId, streamSid, twilioCallSid);

        when(mediaStreamTokenService.validateStreamToken(any(), any())).thenReturn(true);
        when(callService.getCallByTwilioSid(any())).thenReturn(Optional.of(call));
        when(mediaStreamService.handleConnected(eq(streamSid), any(), eq(twilioCallSid))).thenReturn(streamSession);
        when(mediaStreamService.handleStart(eq(streamSid), any())).thenReturn(Result.success(null));
        when(session.getId()).thenReturn("ws-session-id");

        String startMessage = """
                {
                    "event": "start",
                    "start": {
                        "streamSid": "%s",
                        "callSid": "%s",
                        "mediaFormat": {
                            "encoding": "audio/x-mulaw",
                            "sampleRate": 8000
                        },
                        "tracks": ["inbound"],
                        "customParameters": {}
                    }
                }
                """.formatted(streamSid, twilioCallSid);

        // When
        handler.handleTextMessage(session, new TextMessage(startMessage));

        // Then
        verify(callService).getCallByTwilioSid(any());
        verify(mediaStreamService).handleConnected(eq(streamSid), any(), eq(twilioCallSid));
        verify(mediaStreamService).handleStart(eq(streamSid), any());
    }

    @Test
    void shouldHandleStartEventWhenCallNotFound() {
        // Given
        String streamSid = "MZ12345678901234567890123456789012";
        String twilioCallSid = "CA12345678901234567890123456789012";

        when(mediaStreamTokenService.validateStreamToken(any(), any())).thenReturn(true);
        when(callService.getCallByTwilioSid(any())).thenReturn(Optional.empty());

        String startMessage = """
                {
                    "event": "start",
                    "start": {
                        "streamSid": "%s",
                        "callSid": "%s",
                        "mediaFormat": {
                            "encoding": "audio/x-mulaw",
                            "sampleRate": 8000
                        },
                        "tracks": ["inbound"],
                        "customParameters": {}
                    }
                }
                """.formatted(streamSid, twilioCallSid);

        // When
        handler.handleTextMessage(session, new TextMessage(startMessage));

        // Then - handleConnected should not be called when call not found
        verify(callService).getCallByTwilioSid(any());
        verify(mediaStreamService, never()).handleConnected(any(), any(), any());
    }

    @Test
    void shouldHandleMediaEvent() {
        // Given
        String streamSid = "MZ12345678901234567890123456789012";
        String mediaMessage = """
                {
                    "event": "media",
                    "streamSid": "%s",
                    "media": {
                        "track": "inbound",
                        "chunk": 42,
                        "payload": "dGVzdCBhdWRpbyBkYXRh"
                    }
                }
                """.formatted(streamSid);

        // When
        handler.handleTextMessage(session, new TextMessage(mediaMessage));

        // Then
        verify(mediaStreamService).handleMedia(eq(streamSid), eq(42L), eq("dGVzdCBhdWRpbyBkYXRh"));
    }

    @Test
    void shouldHandleStopEvent() {
        // Given
        String streamSid = "MZ12345678901234567890123456789012";
        when(mediaStreamService.handleStop(streamSid)).thenReturn(Result.success(null));

        String stopMessage = """
                {
                    "event": "stop",
                    "streamSid": "%s",
                    "stop": {
                        "accountSid": "ACxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"
                    }
                }
                """.formatted(streamSid);

        // When
        handler.handleTextMessage(session, new TextMessage(stopMessage));

        // Then
        verify(mediaStreamService).handleStop(streamSid);
    }

    @Test
    void shouldHandleUnknownEventGracefully() {
        // Given
        String unknownMessage = """
                {
                    "event": "unknown_event",
                    "data": "some data"
                }
                """;

        // When
        handler.handleTextMessage(session, new TextMessage(unknownMessage));

        // Then - no exception thrown, no service calls
        verifyNoInteractions(mediaStreamService);
        verifyNoInteractions(callService);
    }

    @Test
    void shouldHandleMalformedJsonGracefully() {
        // Given
        String malformedMessage = "not valid json";

        // When
        handler.handleTextMessage(session, new TextMessage(malformedMessage));

        // Then - no exception propagated
        verifyNoInteractions(mediaStreamService);
        verifyNoInteractions(callService);
    }

    @Test
    void shouldCleanUpOnConnectionClosed() {
        // Given - first establish a stream via start event
        String streamSid = "MZclose1234567890123456789012345678";
        String twilioCallSid = "CA12345678901234567890123456789012";
        UUID callId = UUID.randomUUID();

        Call call = Call.initiate(
                UUID.randomUUID(),
                TwilioCallSid.of(twilioCallSid),
                CallerId.of("+48123456789"),
                null,
                CallDirection.INBOUND
        );

        MediaStreamSession streamSession = MediaStreamSession.start(callId, streamSid, twilioCallSid);

        when(mediaStreamTokenService.validateStreamToken(any(), any())).thenReturn(true);
        when(callService.getCallByTwilioSid(any())).thenReturn(Optional.of(call));
        when(mediaStreamService.handleConnected(eq(streamSid), any(), eq(twilioCallSid))).thenReturn(streamSession);
        when(mediaStreamService.handleStart(eq(streamSid), any())).thenReturn(Result.success(null));
        when(mediaStreamService.handleStop(streamSid)).thenReturn(Result.success(null));
        when(session.getId()).thenReturn("ws-session-for-close");

        String startMessage = """
                {
                    "event": "start",
                    "start": {
                        "streamSid": "%s",
                        "callSid": "%s",
                        "mediaFormat": {
                            "encoding": "audio/x-mulaw",
                            "sampleRate": 8000
                        },
                        "tracks": ["inbound"],
                        "customParameters": {}
                    }
                }
                """.formatted(streamSid, twilioCallSid);

        handler.handleTextMessage(session, new TextMessage(startMessage));

        // When - connection closed
        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        // Then
        verify(mediaStreamService).handleStop(streamSid);
    }
}
