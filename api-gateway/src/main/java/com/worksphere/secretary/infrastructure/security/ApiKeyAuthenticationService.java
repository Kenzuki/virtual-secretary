package com.worksphere.secretary.infrastructure.security;

import com.worksphere.secretary.tenant.domain.TenantConfiguration;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Service for validating API keys and creating authentication tokens.
 * Authentication is database-backed via api_keys table.
 */
@Service
public class ApiKeyAuthenticationService {

    private final ApiKeyRepository apiKeyRepository;
    private final TenantRepository tenantRepository;
    private final ApiKeyHasher apiKeyHasher;

    public ApiKeyAuthenticationService(ApiKeyRepository apiKeyRepository, TenantRepository tenantRepository, ApiKeyHasher apiKeyHasher) {
        this.apiKeyRepository = apiKeyRepository;
        this.tenantRepository = tenantRepository;
        this.apiKeyHasher = apiKeyHasher;
    }

    /**
     * Validates API key and returns authentication token.
     *
     * @param apiKey the API key to validate
     * @return authenticated token
     * @throws BadCredentialsException if API key is invalid, expired, or tenant not found
     */
    public Authentication authenticate(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new BadCredentialsException("API key is missing");
        }

        String keyHash = apiKeyHasher.hash(apiKey);
        ApiKey apiKeyEntity = apiKeyRepository.findByKeyHash(keyHash)
                .orElseThrow(() -> new BadCredentialsException("Invalid API key"));

        if (apiKeyEntity.isExpired()) {
            throw new BadCredentialsException("API key has expired");
        }

        String tenantName = tenantRepository.findById(apiKeyEntity.getTenantId())
                .map(TenantConfiguration::getCompanyName)
                .orElseThrow(() -> new BadCredentialsException("Tenant not found for API key"));

        ApiKeyPrincipal principal = new ApiKeyPrincipal(
                apiKey,
                apiKeyEntity.getTenantId().toString(),
                tenantName
        );

        return new UsernamePasswordAuthenticationToken(
                principal,
                apiKey,
                List.of(new SimpleGrantedAuthority("ROLE_TENANT"))
        );
    }
}
