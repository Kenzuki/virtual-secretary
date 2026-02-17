package com.worksphere.secretary.telephony.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.Objects;

/**
 * Metadata about a media stream configuration.
 * Contains codec information, sample rate, and track settings from Twilio.
 */
@Embeddable
public class StreamMetadata {

    @Column(name = "codec", length = 20)
    private String codec;

    @Column(name = "sample_rate")
    private Integer sampleRate;

    @Column(name = "track", length = 20)
    private String track;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "custom_parameters", columnDefinition = "jsonb")
    private Map<String, Object> customParameters;

    protected StreamMetadata() {
        // JPA constructor
    }

    public StreamMetadata(String codec, Integer sampleRate, String track, Map<String, Object> customParameters) {
        this.codec = codec;
        this.sampleRate = sampleRate;
        this.track = track;
        this.customParameters = customParameters;
    }

    /**
     * @return true if the stream is configured for bidirectional audio (both inbound and outbound)
     */
    public boolean isBidirectional() {
        return "both_tracks".equals(track) || "both".equals(track);
    }

    public String getCodec() {
        return codec;
    }

    public Integer getSampleRate() {
        return sampleRate;
    }

    public String getTrack() {
        return track;
    }

    public Map<String, Object> getCustomParameters() {
        return customParameters;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        StreamMetadata that = (StreamMetadata) o;
        return Objects.equals(codec, that.codec) &&
                Objects.equals(sampleRate, that.sampleRate) &&
                Objects.equals(track, that.track);
    }

    @Override
    public int hashCode() {
        return Objects.hash(codec, sampleRate, track);
    }

    @Override
    public String toString() {
        return "StreamMetadata{" +
                "codec='" + codec + '\'' +
                ", sampleRate=" + sampleRate +
                ", track='" + track + '\'' +
                '}';
    }
}
