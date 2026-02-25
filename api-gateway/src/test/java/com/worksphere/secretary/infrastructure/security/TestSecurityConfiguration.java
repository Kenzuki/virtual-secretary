package com.worksphere.secretary.infrastructure.security;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;

/**
 * Overrides Spring Security for @WebMvcTest slices.
 * <p>
 * Strategy: use WebSecurityCustomizer.ignoring() for the three groups of
 * endpoints that are permitAll in production but require no authentication
 * at all in tests. This leaves the rest of the default filter chain intact,
 * so @WithMockUser still works for authenticated endpoints.
 */
@TestConfiguration
public class TestSecurityConfiguration {

    @Bean
    public WebSecurityCustomizer webSecurityCustomizer() {
        return web -> web.ignoring()
                .requestMatchers("/api/telephony/webhooks/**")
                .requestMatchers("/api/telephony/escalation/**")
                .requestMatchers("/api/telephony/calls/*/recording/download");
    }
}
