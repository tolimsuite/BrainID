package cn.tolim.brainid.core.token.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;
import cn.tolim.brainid.core.token.domain.IssuedPersonalAccessToken;
import cn.tolim.brainid.core.token.domain.PersonalAccessToken;
import cn.tolim.brainid.core.token.error.TokenErrorCodes;
import cn.tolim.brainid.core.token.repository.NewPersonalAccessToken;
import cn.tolim.brainid.core.token.repository.PersonalAccessTokenRepository;

public final class PersonalAccessTokenService {

    private static final int TOKEN_BYTES = 32;

    private final PersonalAccessTokenRepository personalAccessTokens;
    private final RandomTokens randomTokens;
    private final Digests digests;
    private final Clock clock;

    public PersonalAccessTokenService(
            PersonalAccessTokenRepository personalAccessTokens, CryptoFacade cryptoFacade, Clock clock) {
        this.personalAccessTokens = personalAccessTokens;
        this.randomTokens = cryptoFacade.randomTokens();
        this.digests = cryptoFacade.digests();
        this.clock = clock;
    }

    public IssuedPersonalAccessToken create(long accountId, String name, List<String> scopes, Instant expiresAt) {
        requireNonBlank(name, "name");
        requireScopes(scopes);
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        Instant now = clock.instant();
        if (!expiresAt.isAfter(now)) {
            throw new IllegalArgumentException("expiresAt must be in the future but was " + expiresAt);
        }
        String rawToken = randomTokens.base64Url(TOKEN_BYTES);
        PersonalAccessToken token = personalAccessTokens.create(new NewPersonalAccessToken(
                accountId, name.strip(), digests.sha256Hex(rawToken), scopes, expiresAt, now));
        return new IssuedPersonalAccessToken(rawToken, token);
    }

    public List<PersonalAccessToken> listByAccount(long accountId) {
        return personalAccessTokens.findByAccount(accountId);
    }

    public void revoke(long accountId, long tokenId) {
        if (!personalAccessTokens.revoke(accountId, tokenId, clock.instant())) {
            throw new NotFoundException(TokenErrorCodes.PAT_NOT_FOUND, "personal access token not found: " + tokenId);
        }
    }

    public Optional<PersonalAccessToken> verify(String rawToken) {
        requireNonBlank(rawToken, "rawToken");
        Instant now = clock.instant();
        Optional<PersonalAccessToken> active = personalAccessTokens.findByTokenHash(digests.sha256Hex(rawToken))
                .filter(token -> token.isActiveAt(now));
        active.ifPresent(token -> personalAccessTokens.touchLastUsed(token.id(), now));
        return active.map(token -> token.withLastUsedAt(now));
    }

    public PersonalAccessToken require(String rawToken) {
        return verify(rawToken).orElseThrow(() -> new UnauthorizedException(
                TokenErrorCodes.PAT_INVALID, "personal access token is not valid"));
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
}