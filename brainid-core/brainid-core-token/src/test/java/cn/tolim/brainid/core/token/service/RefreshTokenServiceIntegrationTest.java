package cn.tolim.brainid.core.token.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Duration;
import java.util.List;

import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.core.token.TokenPostgresTestSupport;
import cn.tolim.brainid.core.token.domain.IssuedRefreshToken;
import cn.tolim.brainid.core.token.domain.RefreshToken;
import cn.tolim.brainid.core.token.domain.RefreshTokenStatus;
import cn.tolim.brainid.core.token.error.TokenErrorCodes;
import org.junit.jupiter.api.Test;

class RefreshTokenServiceIntegrationTest extends TokenPostgresTestSupport {

    private static final Duration TTL = Duration.ofDays(7);
    private static final List<String> SCOPES = List.of("openid", "offline_access");

    @Test
    void issuesOpaqueTokenAndStoresOnlyItsHash() {
        IssuedRefreshToken issued = refreshTokenService.issue("account-1", "portal", SCOPES, TTL);

        assertThat(issued.rawToken()).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(issued.expiresAt()).isEqualTo(NOW.plus(TTL));
        assertThat(issued.familyId()).matches("[A-Za-z0-9_-]+");
        assertThat(issued.toString()).doesNotContain(issued.rawToken());

        RefreshToken stored = refreshTokens.findByTokenHash(tokenHash(issued.rawToken())).orElseThrow();
        assertThat(stored.tokenHash()).isEqualTo(tokenHash(issued.rawToken()));
        assertThat(stored.familyId()).isEqualTo(issued.familyId());
        assertThat(stored.subjectId()).isEqualTo("account-1");
        assertThat(stored.clientId()).isEqualTo("portal");
        assertThat(stored.scopes()).containsExactlyElementsOf(SCOPES);
        assertThat(stored.expiresAt()).isEqualTo(NOW.plus(TTL));
        assertThat(stored.rotatedFromHash()).isNull();
        assertThat(stored.usedAt()).isNull();
        assertThat(stored.revokedAt()).isNull();
        assertThat(stored.createdAt()).isEqualTo(NOW);
        assertThat(stored.version()).isZero();
        assertThat(stored.statusAt(NOW)).isEqualTo(RefreshTokenStatus.ACTIVE);
        assertThat(countRowsWithTokenHash("brainid_refresh_tokens", issued.rawToken())).isZero();
    }

    @Test
    void issuesEveryTokenInItsOwnFamily() {
        IssuedRefreshToken first = refreshTokenService.issue("account-1", "portal", SCOPES, TTL);
        IssuedRefreshToken second = refreshTokenService.issue("account-1", "portal", SCOPES, TTL);

        assertThat(first.familyId()).isNotEqualTo(second.familyId());
        assertThat(first.rawToken()).isNotEqualTo(second.rawToken());
    }

    @Test
    void rotatesIntoTheSameFamilyAndMarksTheOldTokenUsed() {
        IssuedRefreshToken first = refreshTokenService.issue("account-1", "portal", SCOPES, TTL);

        IssuedRefreshToken second = refreshTokenService.rotate(first.rawToken(), TTL);

        assertThat(second.familyId()).isEqualTo(first.familyId());
        assertThat(second.rawToken()).isNotEqualTo(first.rawToken());
        assertThat(second.expiresAt()).isEqualTo(NOW.plus(TTL));

        RefreshToken old = refreshTokens.findByTokenHash(tokenHash(first.rawToken())).orElseThrow();
        assertThat(old.usedAt()).isEqualTo(NOW);
        assertThat(old.revokedAt()).isNull();

        RefreshToken rotated = refreshTokens.findByTokenHash(tokenHash(second.rawToken())).orElseThrow();
        assertThat(rotated.rotatedFromHash()).isEqualTo(tokenHash(first.rawToken()));
        assertThat(rotated.subjectId()).isEqualTo("account-1");
        assertThat(rotated.clientId()).isEqualTo("portal");
        assertThat(rotated.scopes()).containsExactlyElementsOf(SCOPES);
        assertThat(rotated.usedAt()).isNull();
        assertThat(refreshTokenService.findActiveByFamily(first.familyId()))
                .extracting(RefreshToken::tokenHash)
                .containsExactly(tokenHash(second.rawToken()));
    }

    @Test
    void rejectsUnknownToken() {
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> refreshTokenService.rotate("synthetic-unknown-refresh-token", TTL))
                .withMessage("refresh token is not valid")
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.TOKEN_INVALID));
    }

    @Test
    void rejectsExpiredToken() {
        IssuedRefreshToken issued = refreshTokenService.issue("account-1", "portal", SCOPES, TTL);
        clock.advance(TTL);

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> refreshTokenService.rotate(issued.rawToken(), TTL))
                .withMessage("refresh token has expired")
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.TOKEN_EXPIRED));
    }

    @Test
    void rejectsTokenOfARevokedFamily() {
        IssuedRefreshToken issued = refreshTokenService.issue("account-1", "portal", SCOPES, TTL);

        refreshTokenService.revokeFamily(issued.familyId());

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> refreshTokenService.rotate(issued.rawToken(), TTL))
                .withMessage("refresh token has been revoked")
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.TOKEN_REVOKED));
        assertThat(refreshTokenService.findActiveByFamily(issued.familyId())).isEmpty();
        assertThat(refreshTokens.findByTokenHash(tokenHash(issued.rawToken())).orElseThrow().revokedAt())
                .isEqualTo(NOW);
    }

    @Test
    void detectsReuseAndRevokesTheWholeFamily() {
        IssuedRefreshToken first = refreshTokenService.issue("account-1", "portal", SCOPES, TTL);
        IssuedRefreshToken second = refreshTokenService.rotate(first.rawToken(), TTL);

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> refreshTokenService.rotate(first.rawToken(), TTL))
                .withMessage("refresh token reuse detected; the token family has been revoked")
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.REFRESH_REUSE_DETECTED));

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> refreshTokenService.rotate(second.rawToken(), TTL))
                .withMessage("refresh token has been revoked")
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.TOKEN_REVOKED));

        assertThat(refreshTokenService.findActiveByFamily(first.familyId())).isEmpty();
        assertThat(refreshTokens.findByTokenHash(tokenHash(first.rawToken())).orElseThrow().revokedAt()).isEqualTo(NOW);
        assertThat(refreshTokens.findByTokenHash(tokenHash(second.rawToken())).orElseThrow().revokedAt()).isEqualTo(NOW);
    }

    @Test
    void revokesEveryTokenOfOneSubjectOnly() {
        IssuedRefreshToken first = refreshTokenService.issue("account-1", "portal", SCOPES, TTL);
        IssuedRefreshToken second = refreshTokenService.issue("account-1", "portal", SCOPES, TTL);
        IssuedRefreshToken other = refreshTokenService.issue("account-2", "portal", SCOPES, TTL);

        refreshTokenService.revokeBySubject("account-1");

        assertThat(refreshTokenService.findActiveBySubject("account-1")).isEmpty();
        assertThat(refreshTokenService.findActiveBySubject("account-2"))
                .extracting(RefreshToken::familyId)
                .containsExactly(other.familyId());
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> refreshTokenService.rotate(first.rawToken(), TTL))
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.TOKEN_REVOKED));
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> refreshTokenService.rotate(second.rawToken(), TTL))
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.TOKEN_REVOKED));
        assertThat(refreshTokenService.rotate(other.rawToken(), TTL).familyId()).isEqualTo(other.familyId());
    }

    @Test
    void rejectsMissingSubjectScopesAndTtl() {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> refreshTokenService.issue(" ", "portal", SCOPES, TTL))
                .withMessage("subjectId must not be blank");
        assertThatExceptionOfType(NullPointerException.class)
                .isThrownBy(() -> refreshTokenService.issue("account-1", "portal", null, TTL))
                .withMessage("scopes must not be null");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> refreshTokenService.issue("account-1", "portal", List.of(" "), TTL))
                .withMessage("scopes must not be blank");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> refreshTokenService.issue("account-1", "portal", SCOPES, Duration.ZERO))
                .withMessage("ttl must be positive but was PT0S");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> refreshTokenService.rotate(" ", TTL))
                .withMessage("rawToken must not be blank");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> refreshTokenService.rotate("synthetic-refresh-token", Duration.ofSeconds(-1)))
                .withMessageContaining("ttl must be positive");
    }
}