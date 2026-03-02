package com.worksphere.secretary.telephony.infrastructure.twilio;

import com.twilio.exception.ApiException;
import com.twilio.rest.api.v2010.account.Call;
import com.twilio.rest.api.v2010.account.CallUpdater;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.io.IOException;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TwilioCallManagerTest {

    private TwilioCallManager twilioCallManager;
    private static final String TEST_CALL_SID = "CAxxxxxxxxxxxxxxxxxxxxxxxxxxxxx";
    private static final String TEST_TWIML_URL = "https://example.com/twiml";
    private static final String TEST_PHONE_NUMBER = "+1234567890";
    private static final String TEST_WEBHOOK_URL = "https://webhook.example.com";
    private static final String TEST_RECORDING_SID = "RE12345678901234567890123456789012";

    private TwilioProperties twilioProperties;

    @BeforeEach
    void setUp() {
        twilioProperties = new TwilioProperties(
                "test-account-sid",
                "test-auth-token",
                TEST_PHONE_NUMBER,
                TEST_WEBHOOK_URL,
                false, // enableSignatureValidation
                new TwilioProperties.Recording(true, 3600, 3600),
                new TwilioProperties.MediaStreaming(true, 1000, 20, true, "changeme-replace-in-production", 300)
        );
        twilioCallManager = new TwilioCallManager(twilioProperties);
    }

    @Test
    void shouldRedirectCallSuccessfully() {
        // Given
        CallUpdater mockUpdater = mock(CallUpdater.class);
        Call mockCall = mock(Call.class);

        when(mockUpdater.setUrl(any(URI.class))).thenReturn(mockUpdater);
        when(mockUpdater.setMethod(any())).thenReturn(mockUpdater);
        when(mockUpdater.update()).thenReturn(mockCall);

        try (MockedStatic<Call> callMock = mockStatic(Call.class)) {
            callMock.when(() -> Call.updater(TEST_CALL_SID)).thenReturn(mockUpdater);

            // When
            Result<Void> result = twilioCallManager.redirectCall(TEST_CALL_SID, TEST_TWIML_URL);

            // Then
            assertTrue(result.isSuccess());
            verify(mockUpdater).setUrl(URI.create(TEST_TWIML_URL));
            verify(mockUpdater).setMethod(com.twilio.http.HttpMethod.POST);
            verify(mockUpdater).update();
        }
    }

    @Test
    void shouldFailToRedirectCallWhenTwilioApiThrowsException() {
        // Given
        CallUpdater mockUpdater = mock(CallUpdater.class);
        ApiException apiException = new ApiException("Invalid call SID", 20404);

        when(mockUpdater.setUrl(any(URI.class))).thenReturn(mockUpdater);
        when(mockUpdater.setMethod(any())).thenReturn(mockUpdater);
        when(mockUpdater.update()).thenThrow(apiException);

        try (MockedStatic<Call> callMock = mockStatic(Call.class)) {
            callMock.when(() -> Call.updater(TEST_CALL_SID)).thenReturn(mockUpdater);

            // When
            Result<Void> result = twilioCallManager.redirectCall(TEST_CALL_SID, TEST_TWIML_URL);

            // Then
            assertTrue(result.isFailure());
            assertTrue(result.getError().isPresent());
            assertTrue(result.getError().get().contains("Failed to redirect call"));
        }
    }

    @Test
    void shouldThrowNullPointerExceptionWhenCallSidIsNull() {
        // When & Then
        assertThrows(NullPointerException.class, () ->
            twilioCallManager.redirectCall(null, TEST_TWIML_URL)
        );
    }

    @Test
    void shouldThrowNullPointerExceptionWhenTwimlUrlIsNull() {
        // When & Then
        assertThrows(NullPointerException.class, () ->
            twilioCallManager.redirectCall(TEST_CALL_SID, null)
        );
    }

    @Test
    void shouldHangupCallSuccessfully() {
        // Given
        CallUpdater mockUpdater = mock(CallUpdater.class);
        Call mockCall = mock(Call.class);

        when(mockUpdater.setStatus(Call.UpdateStatus.COMPLETED)).thenReturn(mockUpdater);
        when(mockUpdater.update()).thenReturn(mockCall);

        try (MockedStatic<Call> callMock = mockStatic(Call.class)) {
            callMock.when(() -> Call.updater(TEST_CALL_SID)).thenReturn(mockUpdater);

            // When
            Result<Void> result = twilioCallManager.hangupCall(TEST_CALL_SID);

            // Then
            assertTrue(result.isSuccess());
            verify(mockUpdater).setStatus(Call.UpdateStatus.COMPLETED);
            verify(mockUpdater).update();
        }
    }

    @Test
    void shouldFailToHangupCallWhenTwilioApiThrowsException() {
        // Given
        CallUpdater mockUpdater = mock(CallUpdater.class);
        ApiException apiException = new ApiException("Call already completed", 20003);

        when(mockUpdater.setStatus(Call.UpdateStatus.COMPLETED)).thenReturn(mockUpdater);
        when(mockUpdater.update()).thenThrow(apiException);

        try (MockedStatic<Call> callMock = mockStatic(Call.class)) {
            callMock.when(() -> Call.updater(TEST_CALL_SID)).thenReturn(mockUpdater);

            // When
            Result<Void> result = twilioCallManager.hangupCall(TEST_CALL_SID);

            // Then
            assertTrue(result.isFailure());
            assertTrue(result.getError().isPresent());
            assertTrue(result.getError().get().contains("Failed to hang up call"));
        }
    }

    @Test
    void shouldThrowNullPointerExceptionWhenHangupCallSidIsNull() {
        // When & Then
        assertThrows(NullPointerException.class, () ->
            twilioCallManager.hangupCall(null)
        );
    }

    @Test
    void shouldValidateE164PhoneNumber() {
        // Given & When & Then
        assertTrue(twilioCallManager.isValidPhoneNumber("+1234567890"));
        assertTrue(twilioCallManager.isValidPhoneNumber("+48123456789"));
        assertTrue(twilioCallManager.isValidPhoneNumber("+123456789012345")); // max 15 digits
        assertTrue(twilioCallManager.isValidPhoneNumber("1234567890")); // without +
    }

    @Test
    void shouldRejectInvalidPhoneNumbers() {
        // Given & When & Then
        assertFalse(twilioCallManager.isValidPhoneNumber(null));
        assertFalse(twilioCallManager.isValidPhoneNumber(""));
        assertFalse(twilioCallManager.isValidPhoneNumber("   "));
        assertFalse(twilioCallManager.isValidPhoneNumber("+0123456789")); // starts with 0
        assertFalse(twilioCallManager.isValidPhoneNumber("+12345678901234567")); // too long (16 digits)
        assertFalse(twilioCallManager.isValidPhoneNumber("+1")); // too short (only 1 digit)
        assertFalse(twilioCallManager.isValidPhoneNumber("abc123"));
    }

    @Test
    void shouldFormatPhoneNumberWithPlusPrefix() {
        // Given
        String numberWithoutPlus = "1234567890";

        // When
        String formatted = twilioCallManager.formatPhoneNumber(numberWithoutPlus);

        // Then
        assertEquals("+1234567890", formatted);
    }

    @Test
    void shouldNotChangePhoneNumberThatAlreadyHasPlusPrefix() {
        // Given
        String numberWithPlus = "+1234567890";

        // When
        String formatted = twilioCallManager.formatPhoneNumber(numberWithPlus);

        // Then
        assertEquals("+1234567890", formatted);
    }

    @Test
    void shouldThrowExceptionWhenFormattingNullPhoneNumber() {
        // When & Then
        assertThrows(IllegalArgumentException.class, () ->
            twilioCallManager.formatPhoneNumber(null)
        );
    }

    @Test
    void shouldThrowExceptionWhenFormattingBlankPhoneNumber() {
        // When & Then
        assertThrows(IllegalArgumentException.class, () ->
            twilioCallManager.formatPhoneNumber("   ")
        );
    }

    @Test
    void shouldReturnTwilioPhoneNumber() {
        // When
        String phoneNumber = twilioCallManager.getTwilioPhoneNumber();

        // Then
        assertEquals(TEST_PHONE_NUMBER, phoneNumber);
    }

    @Test
    void shouldReturnWebhookBaseUrl() {
        // When
        String webhookUrl = twilioCallManager.getWebhookBaseUrl();

        // Then
        assertEquals(TEST_WEBHOOK_URL, webhookUrl);
    }

    @Test
    void shouldHandleUnexpectedExceptionInRedirectCall() {
        // Given
        CallUpdater mockUpdater = mock(CallUpdater.class);
        RuntimeException unexpectedException = new RuntimeException("Unexpected error");

        when(mockUpdater.setUrl(any(URI.class))).thenReturn(mockUpdater);
        when(mockUpdater.setMethod(any())).thenReturn(mockUpdater);
        when(mockUpdater.update()).thenThrow(unexpectedException);

        try (MockedStatic<Call> callMock = mockStatic(Call.class)) {
            callMock.when(() -> Call.updater(TEST_CALL_SID)).thenReturn(mockUpdater);

            // When
            Result<Void> result = twilioCallManager.redirectCall(TEST_CALL_SID, TEST_TWIML_URL);

            // Then
            assertTrue(result.isFailure());
            assertTrue(result.getError().isPresent());
            assertTrue(result.getError().get().contains("Unexpected error redirecting call"));
        }
    }

    @Test
    void shouldHandleUnexpectedExceptionInHangupCall() {
        // Given
        CallUpdater mockUpdater = mock(CallUpdater.class);
        RuntimeException unexpectedException = new RuntimeException("Unexpected error");

        when(mockUpdater.setStatus(Call.UpdateStatus.COMPLETED)).thenReturn(mockUpdater);
        when(mockUpdater.update()).thenThrow(unexpectedException);

        try (MockedStatic<Call> callMock = mockStatic(Call.class)) {
            callMock.when(() -> Call.updater(TEST_CALL_SID)).thenReturn(mockUpdater);

            // When
            Result<Void> result = twilioCallManager.hangupCall(TEST_CALL_SID);

            // Then
            assertTrue(result.isFailure());
            assertTrue(result.getError().isPresent());
            assertTrue(result.getError().get().contains("Unexpected error hanging up call"));
        }
    }

    @Test
    void downloadRecording_returnsBytes_onHttp200() throws Exception {
        // Given
        byte[] expectedBytes = new byte[]{1, 2, 3, 4, 5};
        CloseableHttpClient mockHttpClient = mock(CloseableHttpClient.class);
        ClassicHttpResponse mockResponse = mock(ClassicHttpResponse.class);
        HttpEntity mockEntity = mock(HttpEntity.class);

        when(mockResponse.getCode()).thenReturn(200);
        when(mockResponse.getEntity()).thenReturn(mockEntity);
        when(mockEntity.getContent()).thenReturn(new java.io.ByteArrayInputStream(expectedBytes));
        when(mockEntity.getContentLength()).thenReturn((long) expectedBytes.length);

        when(mockHttpClient.execute(any(), any(HttpClientResponseHandler.class)))
                .thenAnswer(invocation -> {
                    HttpClientResponseHandler<Result<byte[]>> handler = invocation.getArgument(1);
                    return handler.handleResponse(mockResponse);
                });

        TwilioCallManager manager = new TwilioCallManager(twilioProperties, mockHttpClient);

        // When
        Result<byte[]> result = manager.downloadRecording(TEST_RECORDING_SID);

        // Then
        assertTrue(result.isSuccess());
        assertArrayEquals(expectedBytes, result.getValue().orElseThrow());
    }

    @Test
    void downloadRecording_returnsFailure_onHttp403() throws Exception {
        // Given
        CloseableHttpClient mockHttpClient = mock(CloseableHttpClient.class);
        ClassicHttpResponse mockResponse = mock(ClassicHttpResponse.class);

        when(mockResponse.getCode()).thenReturn(403);
        when(mockHttpClient.execute(any(), any(HttpClientResponseHandler.class)))
                .thenAnswer(invocation -> {
                    HttpClientResponseHandler<Result<byte[]>> handler = invocation.getArgument(1);
                    return handler.handleResponse(mockResponse);
                });

        TwilioCallManager manager = new TwilioCallManager(twilioProperties, mockHttpClient);

        // When
        Result<byte[]> result = manager.downloadRecording(TEST_RECORDING_SID);

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().isPresent());
        assertTrue(result.getError().get().contains("HTTP 403"));
    }

    @Test
    void downloadRecording_returnsFailure_onIOException() throws Exception {
        // Given
        CloseableHttpClient mockHttpClient = mock(CloseableHttpClient.class);
        when(mockHttpClient.execute(any(), any(HttpClientResponseHandler.class)))
                .thenThrow(new IOException("Connection refused"));

        TwilioCallManager manager = new TwilioCallManager(twilioProperties, mockHttpClient);

        // When
        Result<byte[]> result = manager.downloadRecording(TEST_RECORDING_SID);

        // Then
        assertTrue(result.isFailure());
        assertTrue(result.getError().isPresent());
        assertTrue(result.getError().get().contains("Connection refused"));
    }

    @Test
    void downloadRecording_throwsNullPointerException_whenSidIsNull() {
        assertThrows(NullPointerException.class, () ->
                twilioCallManager.downloadRecording(null)
        );
    }
}