package com.worksphere.secretary.infrastructure.security;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Service for validating API keys and creating authentication tokens.
 * In MVP, this uses in-memory validation. In production, this should query database.
 */
@Service
public class ApiKeyAuthenticationService {

    // TODO: Replace with database lookup in production
    private static final String DEMO_API_KEY = "sk_demo_12345";
    // This matches the first tenant created by DevDataSeeder (Beauty Salon)
    private static final String DEMO_TENANT_ID = "550e8400-e29b-41d4-a716-446655440001";
    private static final String DEMO_TENANT_NAME = "Salon Piękności Afrodyta";

    /**
     * Validates API key and returns authentication token.
     *
     * @param apiKey the API key to validate
     * @return authenticated token
     * @throws BadCredentialsException if API key is invalid
     */
    public Authentication authenticate(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new BadCredentialsException("API key is missing");
        }

        // TODO: Replace with actual database lookup
        if (!DEMO_API_KEY.equals(apiKey)) {
            throw new BadCredentialsException("Invalid API key");
        }

        ApiKeyPrincipal principal = new ApiKeyPrincipal(
                apiKey,
                DEMO_TENANT_ID,
                DEMO_TENANT_NAME
        );

        return new UsernamePasswordAuthenticationToken(
                principal,
                apiKey,
                List.of(new SimpleGrantedAuthority("ROLE_TENANT"))
        );
    }
}
