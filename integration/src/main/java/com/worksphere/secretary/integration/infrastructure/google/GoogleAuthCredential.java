package com.worksphere.secretary.integration.infrastructure.google;

import com.google.api.client.http.HttpRequest;
import com.google.api.client.http.HttpRequestInitializer;

/**
 * HTTP request initializer that adds OAuth 2.0 Bearer token to all requests.
 */
public class GoogleAuthCredential implements HttpRequestInitializer {

    private final String accessToken;

    public GoogleAuthCredential(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalArgumentException("accessToken cannot be null or blank");
        }
        this.accessToken = accessToken;
    }

    @Override
    public void initialize(HttpRequest request) {
        request.getHeaders().setAuthorization("Bearer " + accessToken);
    }
}
