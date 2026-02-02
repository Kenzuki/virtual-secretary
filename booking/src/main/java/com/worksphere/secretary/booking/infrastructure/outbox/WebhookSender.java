package com.worksphere.secretary.booking.infrastructure.outbox;

/**
 * Interface for sending webhooks.
 * Implementations can use HTTP client, message queue, or other delivery mechanisms.
 */
public interface WebhookSender {

    /**
     * Send a webhook for a domain event.
     *
     * @param tenantId The tenant ID
     * @param eventType The type of event
     * @param payload The event payload (JSON)
     * @throws WebhookDeliveryException if the webhook cannot be delivered
     */
    void send(String tenantId, String eventType, String payload) throws WebhookDeliveryException;
}
