package com.worksphere.secretary.telephony.infrastructure.whisper;

/**
 * Response DTO from the Speaches (faster-whisper) OpenAI-compatible transcription API.
 */
public record WhisperTranscriptionResponse(String text) {}
