package cn.tolim.brainid.core.token.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;

import cn.dev33.satoken.jwt.SaJwtUtil;
import cn.tolim.brainid.core.token.config.TokenProperties;
import cn.tolim.brainid.core.token.domain.IssuedAccessToken;

public final class AccessTokenIssuer {

    private final String secretKey;
    private final String loginType;
    private final Duration accessTokenTtl;
    private final Clock clock;

    public AccessTokenIssuer(TokenProperties properties, Clock clock) {
        this.secretKey = properties.secretKey();
        this.loginType = properties.loginType();
        this.accessTokenTtl = properties.accessTokenTtl();
        this.clock = clock;
    }

    public IssuedAccessToken issue(String subjectId) {
        return issue(subjectId, Map.of());
    }

    public IssuedAccessToken issue(String subjectId, Map<String, Object> extraClaims) {
        if (subjectId == null || subjectId.isBlank()) {
            throw new IllegalArgumentException("subjectId must not be blank");
        }
        Objects.requireNonNull(extraClaims, "extraClaims must not be null");
        Instant issuedAt = clock.instant();
        // access tokens are not device-scoped, so the device type claim stays empty
        String token = SaJwtUtil.createToken(
                loginType, subjectId, null, accessTokenTtl.toSeconds(), extraClaims, secretKey);
        return new IssuedAccessToken(token, issuedAt.plus(accessTokenTtl));
    }
}