package com.worksphere.secretary.telephony.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Configuration properties for the voice processing pipeline.
 * <p>
 * Stage 8.3: Voice Pipeline Configuration
 */
@ConfigurationProperties(prefix = "voice-pipeline")
@Validated
public class VoicePipelineProperties {

    /**
     * Minimum STT confidence threshold (0.0 - 1.0).
     * Transcripts below this threshold trigger clarification.
     */
    @Min(0)
    @Max(1)
    private double minConfidenceThreshold = 0.6;

    /**
     * Maximum acceptable pipeline latency in milliseconds.
     * Latencies above this threshold trigger warnings.
     */
    @Min(100)
    private long maxLatencyWarningMs = 2000;

    /**
     * Message to send when STT confidence is too low.
     */
    @NotBlank
    private String lowConfidenceClarificationMessage =
            "Przepraszam, nie dosłyszałem. Czy możesz powtórzyć?";

    /**
     * Message to send when processing encounters an error.
     */
    @NotBlank
    private String processingErrorMessage =
            "Przepraszam, wystąpił problem z przetwarzaniem. Proszę poczekać, łączę z konsultantem.";

    /**
     * Enable detailed pipeline metrics logging.
     */
    private boolean enableMetricsLogging = true;

    /**
     * Enable graceful degradation on errors.
     * When true, errors trigger escalation instead of call termination.
     */
    private boolean enableGracefulDegradation = true;

    /**
     * Default greeting message to use when AI generation fails.
     */
    @NotBlank
    private String defaultGreetingMessage = "Witam w wirtualnym sekretariacie. W czym mogę pomóc?";

    /**
     * Whether to use AI-generated contextual greetings.
     * If false, always uses defaultGreetingMessage.
     */
    private boolean useAIGeneratedGreeting = false;

    /**
     * Default goodbye message to use.
     */
    @NotBlank
    private String defaultGoodbyeMessage = "Dziękuję za rozmowę. Do widzenia!";

    /**
     * Wait time in milliseconds for TTS to complete before call termination.
     */
    @Min(0)
    private long goodbyeTTSCompletionWaitMs = 3000;

    /**
     * Maximum consecutive errors before auto-escalation.
     */
    @Min(1)
    private int maxConsecutiveErrors = 3;

    /**
     * Enable fallback to Twilio TTS when ElevenLabs fails.
     */
    private boolean enableFallbackToTwilioTTS = true;

    /**
     * Enable auto-escalation on critical errors.
     */
    private boolean enableAutoEscalationOnCriticalErrors = true;

    /**
     * Maximum conversation duration in seconds before timeout.
     */
    @Min(60)
    private long conversationTimeoutSeconds = 300;

    /**
     * User silence timeout in seconds before prompting.
     */
    @Min(5)
    private long userSilenceTimeoutSeconds = 30;

    /**
     * Timeout in seconds to wait for response after silence prompt.
     */
    @Min(5)
    private long silencePromptTimeoutSeconds = 15;

    /**
     * Message to offer escalation when at moderate degradation level.
     */
    @NotBlank
    private String degradationEscalationOfferMessage =
            "Przepraszam za problemy techniczne. Czy chciałbyś porozmawiać z naszym konsultantem?";

    /**
     * Message to use when forcing escalation at critical degradation level.
     */
    @NotBlank
    private String criticalDegradationMessage =
            "Przepraszam, mamy poważne problemy techniczne. Łączę Cię z naszym konsultantem.";

    /**
     * Enable proactive escalation offer at moderate degradation level.
     */
    private boolean enableProactiveEscalationOffer = true;

    /**
     * Message to send when user is silent for too long.
     * Stage 10.1 - Phase 5: Timeout Handling
     */
    @NotBlank
    private String silencePromptMessage = "Czy jesteś tam? Czy mogę jeszcze w czymś pomóc?";

    /**
     * Message to send when conversation reaches maximum duration.
     * Stage 10.1 - Phase 5: Timeout Handling
     */
    @NotBlank
    private String conversationTimeoutMessage =
            "Przepraszam, osiągnęliśmy maksymalny czas rozmowy. Czy mogę Cię połączyć z konsultantem?";

    /**
     * Message to send when ending call due to extended silence.
     * Stage 10.1 - Phase 5: Timeout Handling
     */
    @NotBlank
    private String extendedSilenceGoodbyeMessage =
            "Nie otrzymuję odpowiedzi. Kończę połączenie. Dziękuję za kontakt.";

    // Getters and setters

    public double getMinConfidenceThreshold() {
        return minConfidenceThreshold;
    }

    public void setMinConfidenceThreshold(double minConfidenceThreshold) {
        this.minConfidenceThreshold = minConfidenceThreshold;
    }

    public long getMaxLatencyWarningMs() {
        return maxLatencyWarningMs;
    }

    public void setMaxLatencyWarningMs(long maxLatencyWarningMs) {
        this.maxLatencyWarningMs = maxLatencyWarningMs;
    }

    public String getLowConfidenceClarificationMessage() {
        return lowConfidenceClarificationMessage;
    }

    public void setLowConfidenceClarificationMessage(String lowConfidenceClarificationMessage) {
        this.lowConfidenceClarificationMessage = lowConfidenceClarificationMessage;
    }

    public String getProcessingErrorMessage() {
        return processingErrorMessage;
    }

    public void setProcessingErrorMessage(String processingErrorMessage) {
        this.processingErrorMessage = processingErrorMessage;
    }

    public boolean isEnableMetricsLogging() {
        return enableMetricsLogging;
    }

    public void setEnableMetricsLogging(boolean enableMetricsLogging) {
        this.enableMetricsLogging = enableMetricsLogging;
    }

    public boolean isEnableGracefulDegradation() {
        return enableGracefulDegradation;
    }

    public void setEnableGracefulDegradation(boolean enableGracefulDegradation) {
        this.enableGracefulDegradation = enableGracefulDegradation;
    }

    public String getDefaultGreetingMessage() {
        return defaultGreetingMessage;
    }

    public void setDefaultGreetingMessage(String defaultGreetingMessage) {
        this.defaultGreetingMessage = defaultGreetingMessage;
    }

    public boolean isUseAIGeneratedGreeting() {
        return useAIGeneratedGreeting;
    }

    public void setUseAIGeneratedGreeting(boolean useAIGeneratedGreeting) {
        this.useAIGeneratedGreeting = useAIGeneratedGreeting;
    }

    public String getDefaultGoodbyeMessage() {
        return defaultGoodbyeMessage;
    }

    public void setDefaultGoodbyeMessage(String defaultGoodbyeMessage) {
        this.defaultGoodbyeMessage = defaultGoodbyeMessage;
    }

    public long getGoodbyeTTSCompletionWaitMs() {
        return goodbyeTTSCompletionWaitMs;
    }

    public void setGoodbyeTTSCompletionWaitMs(long goodbyeTTSCompletionWaitMs) {
        this.goodbyeTTSCompletionWaitMs = goodbyeTTSCompletionWaitMs;
    }

    public int getMaxConsecutiveErrors() {
        return maxConsecutiveErrors;
    }

    public void setMaxConsecutiveErrors(int maxConsecutiveErrors) {
        this.maxConsecutiveErrors = maxConsecutiveErrors;
    }

    public boolean isEnableFallbackToTwilioTTS() {
        return enableFallbackToTwilioTTS;
    }

    public void setEnableFallbackToTwilioTTS(boolean enableFallbackToTwilioTTS) {
        this.enableFallbackToTwilioTTS = enableFallbackToTwilioTTS;
    }

    public boolean isEnableAutoEscalationOnCriticalErrors() {
        return enableAutoEscalationOnCriticalErrors;
    }

    public void setEnableAutoEscalationOnCriticalErrors(boolean enableAutoEscalationOnCriticalErrors) {
        this.enableAutoEscalationOnCriticalErrors = enableAutoEscalationOnCriticalErrors;
    }

    public long getConversationTimeoutSeconds() {
        return conversationTimeoutSeconds;
    }

    public void setConversationTimeoutSeconds(long conversationTimeoutSeconds) {
        this.conversationTimeoutSeconds = conversationTimeoutSeconds;
    }

    public long getUserSilenceTimeoutSeconds() {
        return userSilenceTimeoutSeconds;
    }

    public void setUserSilenceTimeoutSeconds(long userSilenceTimeoutSeconds) {
        this.userSilenceTimeoutSeconds = userSilenceTimeoutSeconds;
    }

    public long getSilencePromptTimeoutSeconds() {
        return silencePromptTimeoutSeconds;
    }

    public void setSilencePromptTimeoutSeconds(long silencePromptTimeoutSeconds) {
        this.silencePromptTimeoutSeconds = silencePromptTimeoutSeconds;
    }

    public String getDegradationEscalationOfferMessage() {
        return degradationEscalationOfferMessage;
    }

    public void setDegradationEscalationOfferMessage(String degradationEscalationOfferMessage) {
        this.degradationEscalationOfferMessage = degradationEscalationOfferMessage;
    }

    public String getCriticalDegradationMessage() {
        return criticalDegradationMessage;
    }

    public void setCriticalDegradationMessage(String criticalDegradationMessage) {
        this.criticalDegradationMessage = criticalDegradationMessage;
    }

    public boolean isEnableProactiveEscalationOffer() {
        return enableProactiveEscalationOffer;
    }

    public void setEnableProactiveEscalationOffer(boolean enableProactiveEscalationOffer) {
        this.enableProactiveEscalationOffer = enableProactiveEscalationOffer;
    }

    public String getSilencePromptMessage() {
        return silencePromptMessage;
    }

    public void setSilencePromptMessage(String silencePromptMessage) {
        this.silencePromptMessage = silencePromptMessage;
    }

    public String getConversationTimeoutMessage() {
        return conversationTimeoutMessage;
    }

    public void setConversationTimeoutMessage(String conversationTimeoutMessage) {
        this.conversationTimeoutMessage = conversationTimeoutMessage;
    }

    public String getExtendedSilenceGoodbyeMessage() {
        return extendedSilenceGoodbyeMessage;
    }

    public void setExtendedSilenceGoodbyeMessage(String extendedSilenceGoodbyeMessage) {
        this.extendedSilenceGoodbyeMessage = extendedSilenceGoodbyeMessage;
    }
}
