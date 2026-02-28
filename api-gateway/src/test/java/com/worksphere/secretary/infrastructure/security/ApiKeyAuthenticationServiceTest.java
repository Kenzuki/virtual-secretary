package com.worksphere.secretary.infrastructure.security;

import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiKeyAuthenticationServiceTest {

    @Mock
    private ApiKeyRepository apiKeyRepository;

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private TenantConfiguration tenantConfiguration;

    private ApiKeyAuthenticationService service;
    private String keyHash;

    private static final String TEST_HASH_SECRET = "test-hmac-secret-for-unit-tests";
    private static final String RAW_KEY = "sk_test_abc123";
    private static final UUID TENANT_ID = UUID.randomUUID();
    private static final String TENANT_NAME = "Test Tenant";

    @BeforeEach
    void setUp() {
        ApiKeyHasher hasher = new ApiKeyHasher(TEST_HASH_SECRET);
        keyHash = hasher.hash(RAW_KEY);
        service = new ApiKeyAuthenticationService(apiKeyRepository, tenantRepository, hasher);
    }

    @Test
    void shouldAuthenticateValidKey() {
        ApiKey apiKey = ApiKey.create(TENANT_ID, keyHash, "Test Key", null);
        when(apiKeyRepository.findByKeyHash(keyHash)).thenReturn(Optional.of(apiKey));
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.of(tenantConfiguration));
        when(tenantConfiguration.getCompanyName()).thenReturn(TENANT_NAME);

        Authentication auth = service.authenticate(RAW_KEY);

        assertThat(auth).isInstanceOf(UsernamePasswordAuthenticationToken.class);
        assertThat(auth.getAuthorities()).hasSize(1);
        assertThat(auth.getAuthorities().iterator().next().getAuthority()).isEqualTo("ROLE_TENANT");

        ApiKeyPrincipal principal = (ApiKeyPrincipal) auth.getPrincipal();

        assertThat(principal).isNotNull();
        assertThat(principal.apiKey()).isEqualTo(RAW_KEY);
        assertThat(principal.tenantId()).isEqualTo(TENANT_ID.toString());
        assertThat(principal.tenantName()).isEqualTo(TENANT_NAME);
    }

    @Test
    void shouldThrowOnNullApiKey() {
        assertThatThrownBy(() -> service.authenticate(null))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("API key is missing");
    }

    @Test
    void shouldThrowOnBlankApiKey() {
        assertThatThrownBy(() -> service.authenticate("   "))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("API key is missing");
    }

    @Test
    void shouldThrowWhenHashNotFound() {
        when(apiKeyRepository.findByKeyHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.authenticate(RAW_KEY))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid API key");
    }

    @Test
    void shouldThrowWhenKeyIsExpired() {
        Instant oneHourAgo = Instant.now().minusSeconds(3600);
        ApiKey expiredKey = ApiKey.create(TENANT_ID, keyHash, "Expired Key", oneHourAgo);
        when(apiKeyRepository.findByKeyHash(keyHash)).thenReturn(Optional.of(expiredKey));

        assertThatThrownBy(() -> service.authenticate(RAW_KEY))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("API key has expired");
    }

    @Test
    void shouldThrowWhenTenantNotFound() {
        ApiKey apiKey = ApiKey.create(TENANT_ID, keyHash, "Test Key", null);
        when(apiKeyRepository.findByKeyHash(keyHash)).thenReturn(Optional.of(apiKey));
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.authenticate(RAW_KEY))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Tenant not found for API key");
    }

    @Test
    void shouldSucceedForKeyWithFutureExpiry() {
        Instant tomorrow = Instant.now().plusSeconds(86400);
        ApiKey apiKey = ApiKey.create(TENANT_ID, keyHash, "Future Key", tomorrow);
        when(apiKeyRepository.findByKeyHash(keyHash)).thenReturn(Optional.of(apiKey));
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.of(tenantConfiguration));
        when(tenantConfiguration.getCompanyName()).thenReturn(TENANT_NAME);

        Authentication auth = service.authenticate(RAW_KEY);

        assertThat(auth).isNotNull();
        ApiKeyPrincipal principal = (ApiKeyPrincipal) auth.getPrincipal();

        assertThat(principal).isNotNull();
        assertThat(principal.tenantId()).isEqualTo(TENANT_ID.toString());
    }
}
