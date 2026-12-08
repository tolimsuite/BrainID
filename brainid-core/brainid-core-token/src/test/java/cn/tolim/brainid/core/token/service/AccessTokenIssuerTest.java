package cn.tolim.brainid.core.token.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import cn.dev33.satoken.jwt.SaJwtUtil;
import cn.dev33.satoken.jwt.exception.SaJwtException;
import cn.tolim.brainid.core.token.MutableClock;
import cn.tolim.brainid.core.token.config.TokenProperties;
import cn.tolim.brainid.core.token.domain.IssuedAccessToken;
import org.junit.jupiter.api.Test;

class AccessTokenIssuerTest {

    private static final String SECRET_KEY = "synthetic-token-module-hs256-secret";
    private static final String OTHER_SECRET_KEY = "synthetic-token-module-other-secret";
    private static final String LOGIN_TYPE = "login";
    private static final Duration ACCESS_TOKEN_TTL = Duration.ofMinutes(15);
    private static final Instant NOW = Instant.parse("2026-04-01T09:00:00Z");

    private final MutableClock clock = MutableClock.at(NOW);
    private final AccessTokenIssuer issuer =
            new AccessTokenIssuer(new TokenProperties(SECRET_KEY, LOGIN_TYPE, ACCESS_TOKEN_TTL), clock);

    @Test
    void issuesTokenThatSaJwtUtilParsesBackToTheSubject() {
        IssuedAccessToken issued = issuer.issue("account-42");

        assertThat(SaJwtUtil.getLoginId(issued.token(), LOGIN_TYPE, SECRET_KEY)).isEqualTo("account-42");
        assertThat(SaJwtUtil.getTimeout(issued.token(), LOGIN_TYPE, SECRET_KEY)).isBetween(890L, 900L);
        assertThat(issued.expiresAt()).isEqualTo(NOW.plus(ACCESS_TOKEN_TTL));
        assertThat(issued.toString()).doesNotContain(issued.token());
    }

    @Test
    void includesExtraClaimsInThePayload() {
        IssuedAccessToken issued = issuer.issue("account-42", Map.of("tenant", "tenant-1", "scope", "reports.read"));

        assertThat(SaJwtUtil.getPayloads(issued.token(), LOGIN_TYPE, SECRET_KEY).get("tenant"))
                .isEqualTo("tenant-1");
        assertThat(SaJwtUtil.getPayloads(issued.token(), LOGIN_TYPE, SECRET_KEY).get("scope"))
                .isEqualTo("reports.read");
        assertThat(SaJwtUtil.getLoginId(issued.token(), LOGIN_TYPE, SECRET_KEY)).isEqualTo("account-42");
    }

    @Test
    void computesExpiryFromTheInjectedClock() {
        clock.advance(Duration.ofMinutes(5));

        IssuedAccessToken issued = issuer.issue("account-42");

        assertThat(issued.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(5)).plus(ACCESS_TOKEN_TTL));
    }

    @Test
    void rejectsTokensVerifiedUnderAnotherSecret() {
        IssuedAccessToken issued = issuer.issue("account-42");

        assertThatExceptionOfType(SaJwtException.class)
                .isThrownBy(() -> SaJwtUtil.getLoginId(issued.token(), LOGIN_TYPE, OTHER_SECRET_KEY));
    }

    @Test
    void rejectsTokensVerifiedUnderAnotherLoginType() {
        IssuedAccessToken issued = issuer.issue("account-42");

        assertThatExceptionOfType(SaJwtException.class)
                .isThrownBy(() -> SaJwtUtil.getLoginId(issued.token(), "resource-server", SECRET_KEY));
    }

    @Test
    void rejectsBlankSubject() {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> issuer.issue(" "))
                .withMessage("subjectId must not be blank");
    }

    @Test
    void rejectsMissingExtraClaims() {
        assertThatExceptionOfType(NullPointerException.class)
                .isThrownBy(() -> issuer.issue("account-42", null))
                .withMessage("extraClaims must not be null");
    }
}