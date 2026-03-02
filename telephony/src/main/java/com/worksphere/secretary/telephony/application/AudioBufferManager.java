package com.worksphere.secretary.telephony.application;

import com.worksphere.secretary.telephony.domain.model.AudioChunk;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Thread-safe manager for audio buffers.
 * Maintains separate incoming and outgoing buffers for each stream session.
 */
@Component
public class AudioBufferManager {

    private static final Logger logger = LoggerFactory.getLogger(AudioBufferManager.class);

    private final int bufferCapacity;
    private final ConcurrentHashMap<String, BlockingQueue<AudioChunk>> incomingBuffers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, BlockingQueue<AudioChunk>> outgoingBuffers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicBoolean> speakingFlags = new ConcurrentHashMap<>();

    public AudioBufferManager(VoicePipelineProperties props) {
        this.bufferCapacity = props.audioBufferCapacity();
    }

    /**
     * Creates buffers for a new stream session.
     *
     * @param streamSid The Twilio stream SID
     */
    public void createBuffers(String streamSid) {
        logger.debug("Creating buffers for stream {}", streamSid);
        incomingBuffers.put(streamSid, new LinkedBlockingQueue<>(bufferCapacity));
        outgoingBuffers.put(streamSid, new LinkedBlockingQueue<>(bufferCapacity));
        speakingFlags.put(streamSid, new AtomicBoolean(false));
    }

    /**
     * Buffers an incoming audio chunk from Twilio.
     *
     * @param chunk The audio chunk to buffer
     * @return true if buffered successfully, false if buffer is full
     */
    public boolean bufferIncoming(AudioChunk chunk) {
        BlockingQueue<AudioChunk> buffer = incomingBuffers.get(chunk.streamSid());
        if (buffer == null) {
            logger.warn("No incoming buffer for stream {}", chunk.streamSid());
            return false;
        }

        boolean added = buffer.offer(chunk);
        if (!added) {
            logger.warn("Incoming buffer full for stream {}, dropping chunk {}",
                    chunk.streamSid(), chunk.sequenceNumber());
        }
        return added;
    }

    /**
     * Buffers an outgoing audio chunk to send to Twilio.
     *
     * @param chunk The audio chunk to buffer
     * @return true if buffered successfully, false if buffer is full
     */
    public boolean bufferOutgoing(AudioChunk chunk) {
        BlockingQueue<AudioChunk> buffer = outgoingBuffers.get(chunk.streamSid());
        if (buffer == null) {
            logger.warn("No outgoing buffer for stream {}", chunk.streamSid());
            return false;
        }

        boolean added = buffer.offer(chunk);
        if (!added) {
            logger.warn("Outgoing buffer full for stream {}, dropping chunk {}",
                    chunk.streamSid(), chunk.sequenceNumber());
        }
        return added;
    }

    /**
     * Polls for an incoming audio chunk (blocking with timeout).
     *
     * @param streamSid  The stream SID
     * @param timeoutMs  Timeout in milliseconds
     * @return Optional containing the chunk if available
     */
    public Optional<AudioChunk> pollIncoming(String streamSid, long timeoutMs) {
        BlockingQueue<AudioChunk> buffer = incomingBuffers.get(streamSid);
        if (buffer == null) {
            return Optional.empty();
        }

        try {
            AudioChunk chunk = buffer.poll(timeoutMs, TimeUnit.MILLISECONDS);
            return Optional.ofNullable(chunk);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.debug("Interrupted while polling incoming buffer for stream {}", streamSid);
            return Optional.empty();
        }
    }

    /**
     * Marks the start of TTS audio output for a stream.
     * Must be called before buffering outgoing audio to close the race window
     * between the check and the buffer operation in handleMedia().
     *
     * @param streamSid The stream SID
     */
    public void markSpeakingStart(String streamSid) {
        speakingFlags.computeIfAbsent(streamSid, _ -> new AtomicBoolean()).set(true);
    }

    /**
     * Marks the end of TTS audio output for a stream.
     * Must be called in a finally block after buffering completes.
     *
     * @param streamSid The stream SID
     */
    public void markSpeakingEnd(String streamSid) {
        AtomicBoolean flag = speakingFlags.get(streamSid);
        if (flag != null) {
            flag.set(false);
        } else {
            logger.warn("markSpeakingEnd called for unknown stream {}", streamSid);
        }
    }

    /**
     * Returns true if the system is currently producing TTS audio for this stream.
     * Checks the explicit speaking flag first (set before buffering starts), then
     * falls back to buffer non-emptiness as a belt-and-suspenders check.
     *
     * @param streamSid The stream SID
     * @return true if speaking flag is set or the outgoing buffer is non-empty
     */
    public boolean hasSpeakingAudio(String streamSid) {
        AtomicBoolean flag = speakingFlags.get(streamSid);
        if (flag != null && flag.get()) {
            return true;
        }
        BlockingQueue<AudioChunk> outgoing = outgoingBuffers.get(streamSid);
        return outgoing != null && !outgoing.isEmpty();
    }

    /**
     * Polls for an outgoing audio chunk (non-blocking).
     *
     * @param streamSid The stream SID
     * @return Optional containing the chunk if available
     */
    public Optional<AudioChunk> pollOutgoing(String streamSid) {
        BlockingQueue<AudioChunk> buffer = outgoingBuffers.get(streamSid);
        if (buffer == null) {
            return Optional.empty();
        }

        AudioChunk chunk = buffer.poll();
        return Optional.ofNullable(chunk);
    }

    /**
     * Clears all buffers for a stream session.
     *
     * @param streamSid The stream SID
     */
    public void clearBuffers(String streamSid) {
        logger.debug("Clearing buffers for stream {}", streamSid);

        BlockingQueue<AudioChunk> incoming = incomingBuffers.remove(streamSid);
        if (incoming != null) {
            incoming.clear();
        }

        BlockingQueue<AudioChunk> outgoing = outgoingBuffers.remove(streamSid);
        if (outgoing != null) {
            outgoing.clear();
        }

        speakingFlags.remove(streamSid);
    }

    /**
     * Gets buffer statistics for a stream session.
     *
     * @param streamSid The stream SID
     * @return Buffer statistics
     */
    public BufferStats getStats(String streamSid) {
        BlockingQueue<AudioChunk> incoming = incomingBuffers.get(streamSid);
        BlockingQueue<AudioChunk> outgoing = outgoingBuffers.get(streamSid);

        int incomingSize = incoming != null ? incoming.size() : 0;
        int outgoingSize = outgoing != null ? outgoing.size() : 0;

        return new BufferStats(incomingSize, outgoingSize);
    }

    /**
     * Buffer statistics record.
     */
    public record BufferStats(int incomingSize, int outgoingSize) {
        @Override
        public @NonNull String toString() {
            return String.format("BufferStats{incoming=%d, outgoing=%d}", incomingSize, outgoingSize);
        }
    }
}
