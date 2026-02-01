package com.worksphere.secretary.integration.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProvider;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;

/**
 * Configuration for OAuth 2.0 client functionality.
 * Sets up client registrations for Google Calendar integration.
 */
@Configuration
@EnableConfigurationProperties(GoogleOAuthProperties.class)
public class OAuth2ClientConfig {

    @Bean
    public ClientRegistrationRepository clientRegistrationRepository(GoogleOAuthProperties properties) {
        return new InMemoryClientRegistrationRepository(googleClientRegistration(properties));
    }

    private ClientRegistration googleClientRegistration(GoogleOAuthProperties properties) {
        return ClientRegistration.withRegistrationId("google")
            .clientId(properties.clientId())
            .clientSecret(properties.clientSecret())
            .scope(properties.scopes())
            .authorizationUri(properties.authorizationUri() != null
                ? properties.authorizationUri()
                : "https://accounts.google.com/o/oauth2/v2/auth")
            .tokenUri(properties.tokenUri() != null
                ? properties.tokenUri()
                : "https://oauth2.googleapis.com/token")
            .userInfoUri(properties.userInfoUri() != null
                ? properties.userInfoUri()
                : "https://www.googleapis.com/oauth2/v3/userinfo")
            .userNameAttributeName("sub")
            .clientName("Google")
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri(properties.redirectUri())
            .build();
    }

    @Bean
    public OAuth2AuthorizedClientManager authorizedClientManager(
            ClientRegistrationRepository clientRegistrationRepository,
            OAuth2AuthorizedClientRepository authorizedClientRepository) {

        OAuth2AuthorizedClientProvider authorizedClientProvider =
            OAuth2AuthorizedClientProviderBuilder.builder()
                .authorizationCode()
                .refreshToken()
                .build();

        DefaultOAuth2AuthorizedClientManager authorizedClientManager =
            new DefaultOAuth2AuthorizedClientManager(
                clientRegistrationRepository,
                authorizedClientRepository);

        authorizedClientManager.setAuthorizedClientProvider(authorizedClientProvider);

        return authorizedClientManager;
    }
}
