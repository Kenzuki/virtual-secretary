package com.worksphere.secretary.booking.infrastructure.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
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
import java.util.Optional;
import java.util.UUID;

/**
 * HTTP-based webhook sender implementation.
 * Sends webhooks to configured endpoints via HTTP POST.
 * Uses per-tenant webhook URLs when configured, with SSRF validation.
 * Signs every request with HMAC-SHA256 in the {@code X-Hub-Signature-256} header.
 */
@Component
public class HttpWebhookSender implements WebhookSender {

    private static final Logger logger = LoggerFactory.getLogger(HttpWebhookSender.class);
    private final RestTemplate restTemplate;
    private final String webhookBaseUrl;
    private final TenantRepository tenantRepository;
    private final WebhookUrlValidator urlValidator;
    private final ObjectMapper objectMapper;
    private final WebhookSignatureService signatureService;

    public HttpWebhookSender(
            @Qualifier("webhookRestTemplate") RestTemplate restTemplate,
            @Value("${webhooks.base-url:http://localhost:5678/webhook}") String webhookBaseUrl,
            TenantRepository tenantRepository,
            WebhookUrlValidator urlValidator,
            ObjectMapper objectMapper,
            WebhookSignatureService signatureService) {
        this.restTemplate = restTemplate;
        this.webhookBaseUrl = webhookBaseUrl;
        this.tenantRepository = tenantRepository;
        this.urlValidator = urlValidator;
        this.objectMapper = objectMapper;
        this.signatureService = signatureService;
    }

    @Override
    public void send(String tenantId, String eventType, String payload) throws WebhookDeliveryException {
        try {
            UUID uuid = UUID.fromString(tenantId);
            Optional<TenantConfiguration> tenant = tenantRepository.findById(uuid);

            String webhookUrl = buildWebhookUrl(tenant, tenantId);
            Optional<String> secret = tenant.flatMap(TenantConfiguration::getWebhookSecret);

            Map<String, Object> body = new HashMap<>();
            body.put("event_type", eventType);
            body.put("tenant_id", tenantId);
            body.put("data", payload);

            String jsonBody = objectMapper.writeValueAsString(body);
            String signature = signatureService.sign(jsonBody, secret);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-Tenant-ID", tenantId);
            headers.set("X-Event-Type", eventType);
            headers.set("X-Hub-Signature-256", signature);

            HttpEntity<String> request = new HttpEntity<>(jsonBody, headers);

            logger.debug("Sending webhook to {} for event {}", webhookUrl, eventType);
            ResponseEntity<String> response = restTemplate.postForEntity(webhookUrl, request, String.class);

            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new WebhookDeliveryException(
                        "Webhook returned non-2xx status: " + response.getStatusCode()
                );
            }

            logger.info("Successfully sent webhook for event {} to tenant {}", eventType, tenantId);
        } catch (WebhookDeliveryException e) {
            throw e;
        } catch (Exception e) {
            logger.error("Failed to send webhook for event {} to tenant {}", eventType, tenantId, e);
            throw new WebhookDeliveryException("Failed to deliver webhook", e);
        }
    }

    private String buildWebhookUrl(Optional<TenantConfiguration> tenant, String tenantId) {
        return tenant
                .flatMap(TenantConfiguration::getWebhookUrl)
                .map(url -> {
                    urlValidator.validate(url);
                    return url;
                })
                .orElse(webhookBaseUrl + "/" + tenantId);
    }
}
