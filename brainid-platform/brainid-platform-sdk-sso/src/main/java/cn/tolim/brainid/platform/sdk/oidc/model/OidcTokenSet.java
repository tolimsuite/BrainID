package cn.tolim.brainid.platform.sdk.oidc.model;

import java.time.Clock;
import java.time.Instant;

public record OidcTokenSet(
        String accessToken,
        String tokenType,
        String refreshToken,
        String idToken,
        String scope,
        Long expiresIn,
        Instant issuedAt,
        Instant expiresAt) {

    public OidcTokenSet {
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalArgumentException("accessToken is required");
        }
        if (tokenType == null || tokenType.isBlank()) {
            tokenType = "Bearer";
        }
        if (issuedAt == null) {
            throw new IllegalArgumentException("issuedAt is required");
        }
    }

    public boolean isExpired() {
        return isExpired(Clock.systemUTC());
    }

    public boolean isExpired(Clock clock) {
        return expiresAt != null && !clock.instant().isBefore(expiresAt);
    }

    public String authorizationHeader() {
        return tokenType + " " + accessToken;
    }

    @Override
    public String toString() {
        return "OidcTokenSet[accessToken=***, tokenType=" + tokenType
                + ", refreshToken=***, idToken=***"
                + ", scope=" + scope
                + ", expiresIn=" + expiresIn
                + ", issuedAt=" + issuedAt
                + ", expiresAt=" + expiresAt
                + "]";
    }
}
