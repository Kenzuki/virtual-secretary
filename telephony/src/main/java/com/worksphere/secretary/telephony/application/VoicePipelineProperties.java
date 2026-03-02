package com.worksphere.secretary.telephony.application;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for the voice processing pipeline.
 * <p>
 * Stage 8.3: Voice Pipeline Configuration
 */
@ConfigurationProperties(prefix = "voice-pipeline")
@Validated
public record VoicePipelineProperties(

        // Minimum STT confidence threshold (0.0 - 1.0). Transcripts below this trigger clarification.
        @Min(0) @Max(1)
        @DefaultValue("0.6")
        double minConfidenceThreshold,

        // Maximum acceptable pipeline latency in milliseconds. Latencies above this trigger warnings.
        @Min(100)
        @DefaultValue("2000")
        long maxLatencyWarningMs,

        // Message to send when STT confidence is too low.
        @NotBlank
        @DefaultValue("Przepraszam, nie dosłyszałem. Czy możesz powtórzyć?")
        String lowConfidenceClarificationMessage,

        // Message to send when processing encounters an error.
        @NotBlank
        @DefaultValue("Przepraszam, wystąpił problem z przetwarzaniem. Proszę poczekać, łączę z konsultantem.")
        String processingErrorMessage,

        // Enable detailed pipeline metrics logging.
        @DefaultValue("true")
        boolean enableMetricsLogging,

        // Enable graceful degradation on errors. When true, errors trigger escalation instead of call termination.
        @DefaultValue("true")
        boolean enableGracefulDegradation,

        // Default greeting message to use when AI generation fails.
        @NotBlank
        @DefaultValue("Witam w wirtualnym sekretariacie. W czym mogę pomóc?")
        String defaultGreetingMessage,

        // Whether to use AI-generated contextual greetings. If false, always uses defaultGreetingMessage.
        @DefaultValue("false")
        boolean useAIGeneratedGreeting,

        // Default goodbye message to use.
        @NotBlank
        @DefaultValue("Dziękuję za rozmowę. Do widzenia!")
        String defaultGoodbyeMessage,

        // Wait time in milliseconds for TTS to complete before call termination.
        @Min(0)
        @DefaultValue("3000")
        long goodbyeTTSCompletionWaitMs,

        // Maximum consecutive errors before auto-escalation.
        @Min(1)
        @DefaultValue("3")
        int maxConsecutiveErrors,

        // Enable fallback to Twilio TTS when ElevenLabs fails.
        @DefaultValue("true")
        boolean enableFallbackToTwilioTTS,

        // Enable auto-escalation on critical errors.
        @DefaultValue("true")
        boolean enableAutoEscalationOnCriticalErrors,

        // Maximum conversation duration in seconds before timeout.
        @Min(1)
        @DefaultValue("300")
        long conversationTimeoutSeconds,

        // User silence timeout in seconds before prompting.
        @Min(1)
        @DefaultValue("30")
        long userSilenceTimeoutSeconds,

        // Timeout in seconds to wait for response after silence prompt.
        @Min(1)
        @DefaultValue("15")
        long silencePromptTimeoutSeconds,

        // Message to offer escalation when at moderate degradation level.
        @NotBlank
        @DefaultValue("Przepraszam za problemy techniczne. Czy chciałbyś porozmawiać z naszym konsultantem?")
        String degradationEscalationOfferMessage,

        // Message to use when forcing escalation at critical degradation level.
        @NotBlank
        @DefaultValue("Przepraszam, mamy poważne problemy techniczne. Łączę Cię z naszym konsultantem.")
        String criticalDegradationMessage,

        // Enable proactive escalation offer at moderate degradation level.
        @DefaultValue("true")
        boolean enableProactiveEscalationOffer,

        // Message to send when user is silent for too long.
        @NotBlank
        @DefaultValue("Czy jesteś tam? Czy mogę jeszcze w czymś pomóc?")
        String silencePromptMessage,

        // Message to send when conversation reaches maximum duration.
        @NotBlank
        @DefaultValue("Przepraszam, osiągnęliśmy maksymalny czas rozmowy. Czy mogę Cię połączyć z konsultantem?")
        String conversationTimeoutMessage,

        // Message to send when ending call due to extended silence.
        @NotBlank
        @DefaultValue("Nie otrzymuję odpowiedzi. Kończę połączenie. Dziękuję za kontakt.")
        String extendedSilenceGoodbyeMessage,

        // Audio buffer capacity per stream (incoming and outgoing queues).
        @Min(1)
        @DefaultValue("1000")
        int audioBufferCapacity,

        // Duration (minutes) after which an inactive media stream session is considered stale.
        @Min(1)
        @DefaultValue("5")
        int staleSessionTimeoutMinutes,

        // How often (milliseconds) Prometheus metrics are refreshed from orchestrator state.
        @Min(100)
        @DefaultValue("5000")
        long metricsExportIntervalMs,

        // How often (number of audio chunks) session state is flushed to the database.
        @Min(1)
        @DefaultValue("100")
        int chunkPersistenceBatchSize

) {
    public VoicePipelineProperties {
        if (lowConfidenceClarificationMessage == null || lowConfidenceClarificationMessage.isBlank()) {
            throw new IllegalArgumentException("lowConfidenceClarificationMessage must not be blank");
        }
        if (processingErrorMessage == null || processingErrorMessage.isBlank()) {
            throw new IllegalArgumentException("processingErrorMessage must not be blank");
        }
        if (defaultGreetingMessage == null || defaultGreetingMessage.isBlank()) {
            throw new IllegalArgumentException("defaultGreetingMessage must not be blank");
        }
        if (defaultGoodbyeMessage == null || defaultGoodbyeMessage.isBlank()) {
            throw new IllegalArgumentException("defaultGoodbyeMessage must not be blank");
        }
        if (degradationEscalationOfferMessage == null || degradationEscalationOfferMessage.isBlank()) {
            throw new IllegalArgumentException("degradationEscalationOfferMessage must not be blank");
        }
        if (criticalDegradationMessage == null || criticalDegradationMessage.isBlank()) {
            throw new IllegalArgumentException("criticalDegradationMessage must not be blank");
        }
        if (silencePromptMessage == null || silencePromptMessage.isBlank()) {
            throw new IllegalArgumentException("silencePromptMessage must not be blank");
        }
        if (conversationTimeoutMessage == null || conversationTimeoutMessage.isBlank()) {
            throw new IllegalArgumentException("conversationTimeoutMessage must not be blank");
        }
        if (extendedSilenceGoodbyeMessage == null || extendedSilenceGoodbyeMessage.isBlank()) {
            throw new IllegalArgumentException("extendedSilenceGoodbyeMessage must not be blank");
        }
    }

    /**
     * Creates a {@code VoicePipelineProperties} instance with all default values hardcoded.
     * Intended for use in tests as a zero-argument starting point.
     */
    public static VoicePipelineProperties withDefaults() {
        return new VoicePipelineProperties(
                0.6,
                2000L,
                "Przepraszam, nie dosłyszałem. Czy możesz powtórzyć?",
                "Przepraszam, wystąpił problem z przetwarzaniem. Proszę poczekać, łączę z konsultantem.",
                true,
                true,
                "Witam w wirtualnym sekretariacie. W czym mogę pomóc?",
                false,
                "Dziękuję za rozmowę. Do widzenia!",
                3000L,
                3,
                true,
                true,
                300L,
                30L,
                15L,
                "Przepraszam za problemy techniczne. Czy chciałbyś porozmawiać z naszym konsultantem?",
                "Przepraszam, mamy poważne problemy techniczne. Łączę Cię z naszym konsultantem.",
                true,
                "Czy jesteś tam? Czy mogę jeszcze w czymś pomóc?",
                "Przepraszam, osiągnęliśmy maksymalny czas rozmowy. Czy mogę Cię połączyć z konsultantem?",
                "Nie otrzymuję odpowiedzi. Kończę połączenie. Dziękuję za kontakt.",
                1000,
                5,
                5000L,
                100
        );
    }
}
