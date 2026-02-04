package com.worksphere.secretary.telephony.infrastructure.deepgram;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * DTOs for Deepgram WebSocket API streaming response.
 * See: <a href="https://developers.deepgram.com/docs/streaming-response">Deepgram Streaming Response</a>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DeepgramTranscriptResponse(
        @JsonProperty("channel") Channel channel,
        @JsonProperty("metadata") Metadata metadata,
        @JsonProperty("type") String type,
        @JsonProperty("is_final") boolean isFinal
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Channel(
            @JsonProperty("alternatives") List<Alternative> alternatives
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Alternative(
            @JsonProperty("transcript") String transcript,
            @JsonProperty("confidence") double confidence,
            @JsonProperty("words") List<Word> words
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Word(
            @JsonProperty("word") String word,
            @JsonProperty("start") double start,
            @JsonProperty("end") double end,
            @JsonProperty("confidence") double confidence,
            @JsonProperty("punctuated_word") String punctuatedWord
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Metadata(
            @JsonProperty("request_id") String requestId,
            @JsonProperty("model_info") ModelInfo modelInfo,
            @JsonProperty("model_uuid") String modelUuid
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ModelInfo(
            @JsonProperty("name") String name,
            @JsonProperty("version") String version,
            @JsonProperty("arch") String arch
    ) {
    }

    /**
     * Extracts the best transcript from the response.
     * Returns empty string if no alternatives available.
     */
    public String getTranscript() {
        if (channel == null || channel.alternatives() == null || channel.alternatives().isEmpty()) {
            return "";
        }
        return channel.alternatives().getFirst().transcript();
    }

    /**
     * Extracts the confidence score from the best alternative.
     * Returns 0.0 if no alternatives available.
     */
    public double getConfidence() {
        if (channel == null || channel.alternatives() == null || channel.alternatives().isEmpty()) {
            return 0.0;
        }
        return channel.alternatives().getFirst().confidence();
    }

    /**
     * Checks if this is a results message (vs metadata/control messages).
     */
    public boolean isResults() {
        return "Results".equalsIgnoreCase(type);
    }
}
