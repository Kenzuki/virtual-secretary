package com.worksphere.secretary.booking.infrastructure.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HttpWebhookSenderTest {

    private static final String BASE_URL = "http://webhook-base";
    private static final String TENANT_WEBHOOK_URL = "https://tenant.example.com/hook";
    private static final String FIXED_SIGNATURE = "sha256=abc123";

    @Mock
    private RestTemplate restTemplate;
    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private WebhookUrlValidator urlValidator;
    @Mock
    private WebhookSignatureService signatureService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpWebhookSender sender;

    @BeforeEach
    void setUp() {
        sender = new HttpWebhookSender(restTemplate, BASE_URL, tenantRepository, urlValidator,
                objectMapper, signatureService);
        lenient().when(signatureService.sign(any(), any())).thenReturn(FIXED_SIGNATURE);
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

    @Test
    @SuppressWarnings("unchecked")
    void send_addsSignatureHeaderWithTenantSecret() throws WebhookDeliveryException {
        UUID tenantId = UUID.randomUUID();
        TenantConfiguration tenant = new TenantConfiguration(TenantId.of(tenantId), "Test Co");
        tenant.setWebhookSecret("my-per-tenant-secret");

        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        String expectedUrl = BASE_URL + "/" + tenantId;
        when(restTemplate.postForEntity(eq(expectedUrl), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok("OK"));
        when(signatureService.sign(any(), eq(Optional.of("my-per-tenant-secret"))))
                .thenReturn("sha256=deadbeef");

        ArgumentCaptor<HttpEntity<String>> captor = ArgumentCaptor.forClass(HttpEntity.class);

        sender.send(tenantId.toString(), "APPOINTMENT_BOOKED", "{}");

        verify(restTemplate).postForEntity(eq(expectedUrl), captor.capture(), eq(String.class));
        String headerValue = captor.getValue().getHeaders().getFirst("X-Hub-Signature-256");
        assertThat(headerValue).isNotBlank().isEqualTo("sha256=deadbeef");
    }

    @Test
    @SuppressWarnings("unchecked")
    void send_addsSignatureHeaderWithFallbackKey() throws WebhookDeliveryException {
        UUID tenantId = UUID.randomUUID();
        // No tenant found — no secret, falls back to global key
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.empty());
        String expectedUrl = BASE_URL + "/" + tenantId;
        when(restTemplate.postForEntity(eq(expectedUrl), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok("OK"));

        ArgumentCaptor<HttpEntity<String>> captor = ArgumentCaptor.forClass(HttpEntity.class);

        sender.send(tenantId.toString(), "APPOINTMENT_BOOKED", "{}");

        verify(signatureService).sign(any(), eq(Optional.empty()));
        verify(restTemplate).postForEntity(eq(expectedUrl), captor.capture(), eq(String.class));
        String headerValue = captor.getValue().getHeaders().getFirst("X-Hub-Signature-256");
        assertThat(headerValue).isNotBlank();
    }

    @Test
    void sign_isSha256PrefixedHex() {
        // Use the package-private constructor to inject a known 32-byte key
        byte[] testKey = Base64.getDecoder().decode("ZGV2LW9ubHkta2V5LW5vdC1mb3ItcHJvZHVjdGlvbiE=");
        WebhookSignatureService realService = new WebhookSignatureService(testKey);

        String result = realService.sign("{\"event\":\"test\"}", Optional.empty());

        assertThat(result).startsWith("sha256=");
        assertThat(result).hasSize(71); // "sha256=" (7) + 64 hex chars
        // Deterministic: same input, same output
        assertThat(result).isEqualTo(realService.sign("{\"event\":\"test\"}", Optional.empty()));
    }
}
