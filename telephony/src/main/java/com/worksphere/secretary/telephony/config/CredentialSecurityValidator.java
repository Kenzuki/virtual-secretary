package com.worksphere.secretary.telephony.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Defense-in-depth credential validator for prod and staging profiles.
 * <p>
 * Fires on {@link ApplicationReadyEvent} and rejects any credential value that
 * contains the substring "changeme" (case-insensitive). This catches the scenario
 * where someone accidentally sets {@code TWILIO_AUTH_TOKEN=changeme} in a production
 * environment file while YAML property resolution technically succeeded.
 * <p>
 * Deepgram and ElevenLabs properties are injected optionally because their Spring beans
 * are conditional on the active STT/TTS provider setting. When a different provider is
 * configured (e.g. Whisper/Piper), these beans are absent and are simply skipped.
 */
@Component
@Profile({"prod", "staging"})
public class CredentialSecurityValidator implements ApplicationListener<ApplicationReadyEvent> {

    private static final Logger log = LoggerFactory.getLogger(CredentialSecurityValidator.class);

    private final TwilioProperties twilioProperties;
    private final DeepgramProperties deepgramProperties;
    private final ElevenLabsProperties elevenLabsProperties;

    public CredentialSecurityValidator(
            TwilioProperties twilioProperties,
            @Autowired(required = false) DeepgramProperties deepgramProperties,
            @Autowired(required = false) ElevenLabsProperties elevenLabsProperties) {
        this.twilioProperties = twilioProperties;
        this.deepgramProperties = deepgramProperties;
        this.elevenLabsProperties = elevenLabsProperties;
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        List<String> violations = new ArrayList<>();

        checkCredential(violations, "telephony.twilio.account-sid", twilioProperties.accountSid());
        checkCredential(violations, "telephony.twilio.auth-token", twilioProperties.authToken());
        checkCredential(violations, "telephony.twilio.media-streaming.stream-token-secret",
                twilioProperties.mediaStreaming().streamTokenSecret());

        if (deepgramProperties != null) {
            checkCredential(violations, "spring.deepgram.api-key", deepgramProperties.apiKey());
        }
        if (elevenLabsProperties != null) {
            checkCredential(violations, "spring.eleven-labs.api-key", elevenLabsProperties.apiKey());
        }

        if (!violations.isEmpty()) {
            String message = "Insecure credential placeholders detected: " +
                    String.join(", ", violations) +
                    ". Replace all 'changeme' values with real credentials before starting in this profile.";
            log.error(message);
            throw new IllegalStateException(message);
        }
    }

    private void checkCredential(List<String> violations, String propertyName, String value) {
        if (value != null && value.toLowerCase().contains("changeme")) {
            violations.add(propertyName);
        }
    }
}
