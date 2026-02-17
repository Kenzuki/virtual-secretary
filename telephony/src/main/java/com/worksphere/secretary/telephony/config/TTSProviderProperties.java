package com.worksphere.secretary.telephony.config;

/**
 * Generic interface for TTS provider configuration.
 * Decouples SpeechSynthesisService from specific TTS provider implementations.
 */
public interface TTSProviderProperties {

    String defaultVoiceId();
}
