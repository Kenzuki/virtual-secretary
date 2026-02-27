package com.worksphere.secretary.telephony.repository;

import com.worksphere.secretary.telephony.domain.model.MediaStreamSession;
import com.worksphere.secretary.telephony.domain.model.StreamStatus;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for managing MediaStreamSession persistence.
 */
@Repository
public interface MediaStreamSessionRepository extends JpaRepository<MediaStreamSession, UUID> {

    /**
     * Finds a stream session by Twilio stream SID.
     * Cached with 1-minute TTL for fast lookup during active streaming.
     *
     * @param streamSid The Twilio stream SID
     * @return Optional containing the session if found
     */
    @Cacheable(value = "sessions", key = "#streamSid", unless = "#result == null || !#result.isPresent()")
    Optional<MediaStreamSession> findByStreamSid(String streamSid);

    /**
     * Finds a stream session by call ID.
     * Cached with 1-minute TTL for fast lookup during active streaming.
     *
     * @param callId The call ID
     * @return Optional containing the session if found
     */
    @Cacheable(value = "sessions", key = "'call-' + #callId", unless = "#result == null || !#result.isPresent()")
    Optional<MediaStreamSession> findByCallId(UUID callId);

    /**
     * Finds all stream sessions with a given status.
     *
     * @param status The stream status
     * @return List of matching sessions
     */
    List<MediaStreamSession> findByStatus(StreamStatus status);
}
