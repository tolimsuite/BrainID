package cn.tolim.brainid.core.token.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;
import cn.tolim.brainid.core.token.domain.IssuedRefreshToken;
import cn.tolim.brainid.core.token.domain.RefreshToken;
import cn.tolim.brainid.core.token.domain.RefreshTokenStatus;
import cn.tolim.brainid.core.token.error.TokenErrorCodes;
import cn.tolim.brainid.core.token.repository.NewRefreshToken;
import cn.tolim.brainid.core.token.repository.RefreshTokenRepository;

public final class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;
    private static final int FAMILY_ID_BYTES = 16;

    private final RefreshTokenRepository refreshTokens;
    private final RandomTokens randomTokens;
    private final Digests digests;
    private final Clock clock;

    public RefreshTokenService(RefreshTokenRepository refreshTokens, CryptoFacade cryptoFacade, Clock clock) {
        this.refreshTokens = refreshTokens;
        this.randomTokens = cryptoFacade.randomTokens();
        this.digests = cryptoFacade.digests();
        this.clock = clock;
    }

    public IssuedRefreshToken issue(String subjectId, String clientId, List<String> scopes, Duration ttl) {
        requireNonBlank(subjectId, "subjectId");
        requireScopes(scopes);
        requirePositive(ttl, "ttl");
        Instant now = clock.instant();
        return issueWithinFamily(
                randomTokens.base64Url(FAMILY_ID_BYTES), subjectId, clientId, scopes, null, now, now.plus(ttl));
    }

    public IssuedRefreshToken rotate(String rawToken, Duration ttl) {
        requireNonBlank(rawToken, "rawToken");
        requirePositive(ttl, "ttl");
        Instant now = clock.instant();
        String tokenHash = digests.sha256Hex(rawToken);
        RefreshToken current = refreshTokens.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException(
                        TokenErrorCodes.TOKEN_INVALID, "refresh token is not valid"));
        RefreshTokenStatus status = current.statusAt(now);
        if (status == RefreshTokenStatus.USED) {
            throw reuseDetected(current.familyId(), now);
        }
        if (status == RefreshTokenStatus.REVOKED) {
            throw new UnauthorizedException(TokenErrorCodes.TOKEN_REVOKED, "refresh token has been revoked");
        }
        if (status == RefreshTokenStatus.EXPIRED) {
            throw new UnauthorizedException(TokenErrorCodes.TOKEN_EXPIRED, "refresh token has expired");
        }
        if (!refreshTokens.markUsed(current.id(), now)) {
            throw reuseDetected(current.familyId(), now);
        }
        return issueWithinFamily(
                current.familyId(),
                current.subjectId(),
                current.clientId(),
                current.scopes(),
                tokenHash,
                now,
                now.plus(ttl));
    }

    public void revokeBySubject(String subjectId) {
        requireNonBlank(subjectId, "subjectId");
        refreshTokens.revokeSubject(subjectId, clock.instant());
    }

    public void revokeFamily(String familyId) {
        requireNonBlank(familyId, "familyId");
        refreshTokens.revokeFamily(familyId, clock.instant());
    }

    public List<RefreshToken> findActiveBySubject(String subjectId) {
        requireNonBlank(subjectId, "subjectId");
        return refreshTokens.findActiveBySubject(subjectId, clock.instant());
    }

    public List<RefreshToken> findActiveByFamily(String familyId) {
        requireNonBlank(familyId, "familyId");
        return refreshTokens.findActiveByFamily(familyId, clock.instant());
    }

    private IssuedRefreshToken issueWithinFamily(
            String familyId,
            String subjectId,
            String clientId,
            List<String> scopes,
            String rotatedFromHash,
            Instant issuedAt,
            Instant expiresAt) {
        String rawToken = randomTokens.base64Url(TOKEN_BYTES);
        String tokenHash = digests.sha256Hex(rawToken);
        refreshTokens.create(new NewRefreshToken(
                tokenHash, familyId, subjectId, clientId, scopes, expiresAt, rotatedFromHash, issuedAt));
        return new IssuedRefreshToken(rawToken, familyId, expiresAt);
    }

    private UnauthorizedException reuseDetected(String familyId, Instant now) {
        refreshTokens.revokeFamily(familyId, now);
        return new UnauthorizedException(
                TokenErrorCodes.REFRESH_REUSE_DETECTED,
                "refresh token reuse detected; the token family has been revoked");
    }

    private static void requireScopes(List<String> scopes) {
        Objects.requireNonNull(scopes, "scopes must not be null");
        for (String scope : scopes) {
            requireNonBlank(scope, "scopes");
        }
    }

    private static void requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }

    private static void requirePositive(Duration ttl, String field) {
        if (ttl == null || ttl.isZero() || ttl.isNegative() || ttl.toMillis() < 1) {
            throw new IllegalArgumentException(field + " must be positive but was " + ttl);
        }
    }
}