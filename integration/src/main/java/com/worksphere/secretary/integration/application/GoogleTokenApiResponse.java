package com.worksphere.secretary.integration.application;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GoogleTokenApiResponse(
    @JsonProperty("access_token")  String accessToken,
    @JsonProperty("refresh_token") String refreshToken,
    @JsonProperty("expires_in")    Long expiresIn,
    @JsonProperty("scope")         String scope
) {
    public long effectiveExpiresIn() {
        return expiresIn != null ? expiresIn : 3600L;
    }
}
