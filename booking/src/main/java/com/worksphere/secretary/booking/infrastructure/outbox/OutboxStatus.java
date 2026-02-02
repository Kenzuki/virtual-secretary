package com.worksphere.secretary.booking.infrastructure.outbox;

/**
 * Status of an outbox message.
 */
public enum OutboxStatus {
    /**
     * Message is waiting to be processed.
     */
    PENDING,

    /**
     * Message is currently being processed.
     */
    PROCESSING,

    /**
     * Message has been successfully processed.
     */
    PROCESSED,

    /**
     * Message processing failed after max retries.
     */
    FAILED
}
