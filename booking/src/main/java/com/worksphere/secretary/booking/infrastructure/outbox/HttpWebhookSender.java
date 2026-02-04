package com.worksphere.secretary.booking.infrastructure.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * HTTP-based webhook sender implementation.
 * Sends webhooks to configured endpoints via HTTP POST.
 */
@Component
public class HttpWebhookSender implements WebhookSender {

    private static final Logger logger = LoggerFactory.getLogger(HttpWebhookSender.class);
    private final RestTemplate restTemplate;
    private final String webhookBaseUrl;

    public HttpWebhookSender(
            @Qualifier("webhookRestTemplate") RestTemplate restTemplate,
            @Value("${webhooks.base-url:http://localhost:5678/webhook}") String webhookBaseUrl) {
        this.restTemplate = restTemplate;
        this.webhookBaseUrl = webhookBaseUrl;
    }

    @Override
    public void send(String tenantId, String eventType, String payload) throws WebhookDeliveryException {
        try {
            String webhookUrl = buildWebhookUrl(tenantId);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-Tenant-ID", tenantId);
            headers.set("X-Event-Type", eventType);

            Map<String, Object> body = new HashMap<>();
            body.put("event_type", eventType);
            body.put("tenant_id", tenantId);
            body.put("data", payload);

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

            logger.debug("Sending webhook to {} for event {}", webhookUrl, eventType);
            ResponseEntity<String> response = restTemplate.postForEntity(webhookUrl, request, String.class);

            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new WebhookDeliveryException(
                        "Webhook returned non-2xx status: " + response.getStatusCode()
                );
            }

            logger.info("Successfully sent webhook for event {} to tenant {}", eventType, tenantId);
        } catch (Exception e) {
            logger.error("Failed to send webhook for event {} to tenant {}", eventType, tenantId, e);
            throw new WebhookDeliveryException("Failed to deliver webhook", e);
        }
    }

    private String buildWebhookUrl(String tenantId) {
        // In a real implementation, this would fetch the webhook URL from tenant configuration
        // For now, we use a base URL with tenant ID
        return webhookBaseUrl + "/" + tenantId;
    }
}
