package com.worksphere.secretary.booking.infrastructure.outbox;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HttpWebhookSenderTest {

    private static final String BASE_URL = "http://webhook-base";
    private static final String TENANT_WEBHOOK_URL = "https://tenant.example.com/hook";

    @Mock
    private RestTemplate restTemplate;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private WebhookUrlValidator urlValidator;

    private HttpWebhookSender sender;

    @BeforeEach
    void setUp() {
        sender = new HttpWebhookSender(restTemplate, BASE_URL, tenantRepository, urlValidator);
    }

    @Test
    void tenantWithValidWebhookUrl_usesValidatedTenantUrl() throws WebhookDeliveryException {
        UUID tenantId = UUID.randomUUID();
        TenantConfiguration tenant = new TenantConfiguration(TenantId.of(tenantId), "Test Co");
        tenant.setWebhookUrl(TENANT_WEBHOOK_URL);

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(restTemplate.postForEntity(eq(TENANT_WEBHOOK_URL), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok("OK"));

        sender.send(tenantId.toString(), "APPOINTMENT_BOOKED", "{\"id\":\"1\"}");

        verify(urlValidator).validate(TENANT_WEBHOOK_URL);
        verify(restTemplate).postForEntity(eq(TENANT_WEBHOOK_URL), any(), eq(String.class));
    }

    @Test
    void tenantWithNoWebhookUrl_fallsBackToBaseUrl() throws WebhookDeliveryException {
        UUID tenantId = UUID.randomUUID();
        TenantConfiguration tenant = new TenantConfiguration(TenantId.of(tenantId), "Test Co");
        // No webhookUrl set — getWebhookUrl() returns Optional.empty()

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        String expectedUrl = BASE_URL + "/" + tenantId;
        when(restTemplate.postForEntity(eq(expectedUrl), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok("OK"));

        sender.send(tenantId.toString(), "APPOINTMENT_BOOKED", "{\"id\":\"1\"}");

        verifyNoInteractions(urlValidator);
        verify(restTemplate).postForEntity(eq(expectedUrl), any(), eq(String.class));
    }

    @Test
    void validatorThrows_wrapsInWebhookDeliveryException() {
        UUID tenantId = UUID.randomUUID();
        TenantConfiguration tenant = new TenantConfiguration(TenantId.of(tenantId), "Test Co");
        tenant.setWebhookUrl(TENANT_WEBHOOK_URL);

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        doThrow(new IllegalArgumentException("SSRF blocked")).when(urlValidator).validate(TENANT_WEBHOOK_URL);

        assertThatThrownBy(() -> sender.send(tenantId.toString(), "APPOINTMENT_BOOKED", "{}"))
                .isInstanceOf(WebhookDeliveryException.class)
                .hasMessageContaining("Failed to deliver webhook");
    }

    @Test
    void restTemplateReturnsNon2xx_throwsWebhookDeliveryException() {
        UUID tenantId = UUID.randomUUID();
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.empty());
        String fallbackUrl = BASE_URL + "/" + tenantId;
        when(restTemplate.postForEntity(eq(fallbackUrl), any(), eq(String.class)))
                .thenReturn(ResponseEntity.status(500).body("Server Error"));

        assertThatThrownBy(() -> sender.send(tenantId.toString(), "APPOINTMENT_BOOKED", "{}"))
                .isInstanceOf(WebhookDeliveryException.class)
                .hasMessageContaining("non-2xx");
    }
}
