package cn.tolim.brainid.platform.sdk.oidc.model;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record OidcIdToken(
        String subject,
        String issuer,
        List<String> audience,
        Instant expiration,
        Instant issuedAt,
        String nonce,
        Map<String, Object> claims) {

    public OidcIdToken {
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("subject is required");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("issuer is required");
        }
        if (audience == null || audience.isEmpty()) {
            throw new IllegalArgumentException("audience is required");
        }
        if (expiration == null) {
            throw new IllegalArgumentException("expiration is required");
        }
        if (issuedAt == null) {
            throw new IllegalArgumentException("issuedAt is required");
        }
        if (claims == null) {
            throw new IllegalArgumentException("claims are required");
        }
        audience = List.copyOf(audience);
        claims = Collections.unmodifiableMap(new LinkedHashMap<>(claims));
    }

    public Object claim(String name) {
        return claims.get(name);
    }

    public String stringClaim(String name) {
        Object value = claims.get(name);
        return value == null ? null : value.toString();
    }
}
