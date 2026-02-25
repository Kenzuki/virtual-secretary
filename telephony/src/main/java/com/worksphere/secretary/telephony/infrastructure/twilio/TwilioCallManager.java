package com.worksphere.secretary.telephony.infrastructure.twilio;

import com.twilio.exception.ApiException;
import com.twilio.rest.api.v2010.account.Call;
import com.twilio.rest.api.v2010.account.Recording;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;

/**
 * Service for managing Twilio calls.
 * <p>
 * Provides methods to redirect calls and hang up calls using the Twilio REST API.
 * Includes retry logic for handling transient failures.
 */
@Service
public class TwilioCallManager {

    private static final Logger logger = LoggerFactory.getLogger(TwilioCallManager.class);

    private final TwilioProperties twilioProperties;
    private final CloseableHttpClient downloadHttpClient;

    @Autowired
    public TwilioCallManager(TwilioProperties twilioProperties) {
        this(twilioProperties, HttpClients.createDefault());
    }

    /** Package-private constructor for unit testing. */
    TwilioCallManager(TwilioProperties twilioProperties, CloseableHttpClient downloadHttpClient) {
        this.twilioProperties = Objects.requireNonNull(twilioProperties, "TwilioProperties cannot be null");
        this.downloadHttpClient = Objects.requireNonNull(downloadHttpClient, "downloadHttpClient cannot be null");
    }

    /**
     * Redirects a call to a new TwiML URL.
     * <p>
     * This method will retry up to 3 times with exponential backoff if the API call fails.
     *
     * @param callSid the Twilio Call SID
     * @param twimlUrl the new TwiML URL to redirect the call to
     * @return Result with void on success, or failure message
     */
    @Retryable(
            includes = {ApiException.class},
            maxRetries = 3,
            delay = 1000,
            multiplier = 2.0
    )
    public Result<Void> redirectCall(String callSid, String twimlUrl) {
        Objects.requireNonNull(callSid, "Call SID cannot be null");
        Objects.requireNonNull(twimlUrl, "TwiML URL cannot be null");

        logger.info("Redirecting call {} to TwiML URL: {}", callSid, twimlUrl);

        try {
            Call.updater(callSid)
                    .setUrl(URI.create(twimlUrl))
                    .setMethod(com.twilio.http.HttpMethod.POST)
                    .update();

            logger.info("Successfully redirected call {}", callSid);
            return Result.success(null);

        } catch (ApiException e) {
            logger.error("Twilio API error while redirecting call {}: {} (code: {})",
                    callSid, e.getMessage(), e.getCode(), e);
            return Result.failure(String.format("Failed to redirect call: %s", e.getMessage()));

        } catch (Exception e) {
            logger.error("Unexpected error while redirecting call {}", callSid, e);
            return Result.failure(String.format("Unexpected error redirecting call: %s", e.getMessage()));
        }
    }

    /**
     * Hangs up a call.
     * <p>
     * This method will retry up to 3 times with exponential backoff if the API call fails.
     *
     * @param callSid the Twilio Call SID
     * @return Result with void on success, or failure message
     */
    @Retryable(
            includes = {ApiException.class},
            maxRetries = 3,
            delay = 1000,
            multiplier = 2.0
    )
    public Result<Void> hangupCall(String callSid) {
        Objects.requireNonNull(callSid, "Call SID cannot be null");

        logger.info("Hanging up call {}", callSid);

        try {
            Call.updater(callSid)
                    .setStatus(Call.UpdateStatus.COMPLETED)
                    .update();

            logger.info("Successfully hung up call {}", callSid);
            return Result.success(null);

        } catch (ApiException e) {
            logger.error("Twilio API error while hanging up call {}: {} (code: {})",
                    callSid, e.getMessage(), e.getCode(), e);
            return Result.failure(String.format("Failed to hang up call: %s", e.getMessage()));

        } catch (Exception e) {
            logger.error("Unexpected error while hanging up call {}", callSid, e);
            return Result.failure(String.format("Unexpected error hanging up call: %s", e.getMessage()));
        }
    }

    /**
     * Deletes a Twilio recording (GDPR right-to-erasure).
     * <p>
     * This method will retry up to 3 times with exponential backoff if the API call fails.
     *
     * @param recordingSid the Twilio Recording SID
     * @return Result with void on success, or failure message
     */
    @Retryable(
            includes = {ApiException.class},
            maxRetries = 3,
            delay = 1000,
            multiplier = 2.0
    )
    public Result<Void> deleteRecording(String recordingSid) {
        Objects.requireNonNull(recordingSid, "Recording SID cannot be null");

        logger.info("Deleting Twilio recording {}", recordingSid);

        try {
            Recording.deleter(recordingSid).delete();

            logger.info("Successfully deleted Twilio recording {}", recordingSid);
            return Result.success(null);

        } catch (ApiException e) {
            logger.error("Twilio API error while deleting recording {}: {} (code: {})",
                    recordingSid, e.getMessage(), e.getCode(), e);
            return Result.failure(String.format("Failed to delete recording: %s", e.getMessage()));

        } catch (Exception e) {
            logger.error("Unexpected error while deleting recording {}", recordingSid, e);
            return Result.failure(String.format("Unexpected error deleting recording: %s", e.getMessage()));
        }
    }

    /**
     * Downloads a Twilio recording as raw MP3 bytes.
     * <p>
     * Uses Basic auth ({@code accountSid:authToken}) and fetches the .mp3 variant
     * of the recording from the Twilio REST API.
     *
     * @param recordingSid the Twilio Recording SID (e.g. {@code RE...})
     * @return Result with the MP3 bytes on success, or a failure message on HTTP error
     */
    public Result<byte[]> downloadRecording(String recordingSid) {
        Objects.requireNonNull(recordingSid, "Recording SID cannot be null");

        String url = String.format(
                "https://api.twilio.com/2010-04-01/Accounts/%s/Recordings/%s.mp3",
                twilioProperties.accountSid(),
                recordingSid
        );

        logger.info("Downloading recording {} from Twilio", recordingSid);

        String credentials = twilioProperties.accountSid() + ":" + twilioProperties.authToken();
        String encoded = Base64.getEncoder()
                .encodeToString(credentials.getBytes(StandardCharsets.UTF_8));

        HttpGet request = new HttpGet(url);
        request.setHeader("Authorization", "Basic " + encoded);

        try {
            return downloadHttpClient.execute(request, response -> {
                int code = response.getCode();
                if (code == 200) {
                    byte[] bytes = EntityUtils.toByteArray(response.getEntity());
                    logger.info("Downloaded recording {} ({} bytes)", recordingSid, bytes.length);
                    return Result.success(bytes);
                } else {
                    logger.error("Failed to download recording {}: HTTP {}", recordingSid, code);
                    return Result.failure(
                            String.format("Failed to download recording: HTTP %d", code));
                }
            });
        } catch (Exception e) {
            logger.error("Error downloading recording {}", recordingSid, e);
            return Result.failure(
                    String.format("Error downloading recording: %s", e.getMessage()));
        }
    }

    /**
     * Validates a phone number in E.164 format.
     *
     * @param number the phone number to validate
     * @return true if the number is valid, false otherwise
     */
    public boolean isValidPhoneNumber(String number) {
        if (number == null || number.isBlank()) {
            return false;
        }

        // E.164 format: +[country code][number]
        // Length: 1-15 digits after the '+'
        return number.matches("^\\+?[1-9]\\d{1,14}$");
    }

    /**
     * Formats a phone number for Twilio (ensures + prefix).
     *
     * @param number the phone number
     * @return formatted phone number
     */
    public String formatPhoneNumber(String number) {
        if (number == null || number.isBlank()) {
            throw new IllegalArgumentException("Phone number cannot be empty");
        }

        if (number.startsWith("+")) {
            return number;
        }

        return "+" + number;
    }

    /**
     * Gets the configured Twilio phone number.
     *
     * @return the Twilio phone number
     */
    public String getTwilioPhoneNumber() {
        return twilioProperties.phoneNumber();
    }

    /**
     * Gets the webhook base URL.
     *
     * @return the webhook base URL
     */
    public String getWebhookBaseUrl() {
        return twilioProperties.webhookBaseUrl();
    }
}
