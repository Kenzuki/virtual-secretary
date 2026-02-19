package com.worksphere.secretary.telephony.infrastructure.config;

import com.twilio.Twilio;
import com.worksphere.secretary.telephony.config.TwilioProperties;
import com.worksphere.secretary.telephony.infrastructure.logging.LogMasker;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for Twilio SDK client.
 * <p>
 * Initializes the Twilio SDK with account credentials on startup.
 */
@Configuration
public class TwilioClientConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(TwilioClientConfiguration.class);

    private final TwilioProperties twilioProperties;

    public TwilioClientConfiguration(TwilioProperties twilioProperties) {
        this.twilioProperties = twilioProperties;
    }

    /**
     * Initializes the Twilio SDK.
     * <p>
     * This sets the global Twilio credentials used by all SDK operations.
     */
    @PostConstruct
    public void initializeTwilio() {
        logger.info("Initializing Twilio SDK with account SID: {}",
                maskAccountSid(twilioProperties.accountSid()));

        try {
            Twilio.init(
                    twilioProperties.accountSid(),
                    twilioProperties.authToken()
            );

            logger.info("Twilio SDK initialized successfully");
            logger.info("Twilio phone number: {}", LogMasker.maskPhoneNumber(twilioProperties.phoneNumber()));
            logger.info("Webhook base URL: {}", twilioProperties.webhookBaseUrl());
            logger.info("Signature validation enabled: {}", twilioProperties.enableSignatureValidation());

            // Log webhook URLs for easy configuration
            logger.info("Configure these webhook URLs in Twilio Console:");
            logger.info("  - Incoming call: {}", twilioProperties.getIncomingCallWebhookUrl());
            logger.info("  - Status callback: {}", twilioProperties.getStatusCallbackUrl());
            logger.info("  - Recording status: {}", twilioProperties.getRecordingStatusCallbackUrl());

        } catch (Exception e) {
            logger.error("Failed to initialize Twilio SDK", e);
            throw new IllegalStateException("Twilio SDK initialization failed", e);
        }
    }

    /**
     * Cleanup method called on application shutdown.
     */
    @PreDestroy
    public void destroyTwilio() {
        logger.info("Shutting down Twilio SDK");
        try {
            Twilio.destroy();
            logger.info("Twilio SDK shut down successfully");
        } catch (Exception e) {
            logger.warn("Error shutting down Twilio SDK", e);
        }
    }

    /**
     * Masks the account SID for logging (shows only first and last 4 characters).
     *
     * @param accountSid the account SID
     * @return masked SID
     */
    private String maskAccountSid(String accountSid) {
        if (accountSid == null || accountSid.length() <= 8) {
            return "****";
        }
        return accountSid.substring(0, 4) + "****" + accountSid.substring(accountSid.length() - 4);
    }
}
