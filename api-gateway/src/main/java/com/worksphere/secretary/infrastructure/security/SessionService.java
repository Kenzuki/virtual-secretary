package com.worksphere.secretary.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Redis-backed session store.
 * Key format: vsec:session:{uuid} (distinct from vsecretary:cache: prefix).
 * Stores plain JSON — no @class metadata to avoid deserialization issues.
 */
@Service
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);
    private static final String KEY_PREFIX = "vsec:session:";

    private final StringRedisTemplate redisTemplate;
    private final SessionProperties sessionProperties;
    private final ObjectMapper objectMapper;

    public SessionService(StringRedisTemplate redisTemplate, SessionProperties sessionProperties) {
        this.redisTemplate = redisTemplate;
        this.sessionProperties = sessionProperties;
        this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    /**
     * Creates a new session and stores it in Redis.
     *
     * @return the new session ID (UUID)
     */
    public String createSession(String tenantId, String tenantName) {
        String sessionId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Instant expiresAt = now.plus(sessionProperties.ttl());

        SessionData data = new SessionData(tenantId, tenantName, now, expiresAt);

        try {
            String json = objectMapper.writeValueAsString(data);
            redisTemplate.opsForValue().set(KEY_PREFIX + sessionId, json, sessionProperties.ttl());
            log.debug("Created session {} for tenant {}", sessionId, tenantId);
        } catch (Exception e) {
            log.error("Failed to create session for tenant {}", tenantId, e);
            throw new RuntimeException("Session creation failed", e);
        }

        return sessionId;
    }

    /**
     * Finds a session by ID. Returns empty if missing or expired.
     */
    public Optional<SessionData> findSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }

        try {
            String json = redisTemplate.opsForValue().get(KEY_PREFIX + sessionId);
            if (json == null) {
                return Optional.empty();
            }

            SessionData data = objectMapper.readValue(json, SessionData.class);
            if (data.isExpired()) {
                deleteSession(sessionId);
                return Optional.empty();
            }

            return Optional.of(data);
        } catch (Exception e) {
            log.warn("Failed to read session {}: {}", sessionId, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Deletes a session. Idempotent — no error if session doesn't exist.
     */
    public void deleteSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        try {
            redisTemplate.delete(KEY_PREFIX + sessionId);
            log.debug("Deleted session {}", sessionId);
        } catch (Exception e) {
            log.warn("Failed to delete session {}: {}", sessionId, e.getMessage());
        }
    }
}
