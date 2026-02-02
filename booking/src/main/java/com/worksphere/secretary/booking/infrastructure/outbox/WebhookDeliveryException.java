package com.worksphere.secretary.booking.infrastructure.outbox;

/**
 * Exception thrown when webhook delivery fails.
 */
public class WebhookDeliveryException extends Exception {

    public WebhookDeliveryException(String message) {
        super(message);
    }

    public WebhookDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
