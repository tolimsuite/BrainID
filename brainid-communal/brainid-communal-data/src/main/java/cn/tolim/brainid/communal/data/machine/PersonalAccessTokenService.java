package cn.tolim.brainid.communal.data.machine;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.codec.HexUtils;
import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class PersonalAccessTokenService {

    public static final String TOKEN_PREFIX = "pat_";

    private static final int PREFIX_BYTES = 8;

    private static final int SECRET_BYTES = 32;

    private static final int DEFAULT_EXPIRY_DAYS = 90;

    private static final int MAX_EXPIRY_DAYS = 365;

    private static final int MAX_PAGE_SIZE = 100;

    private static final int MAX_QUERY_LENGTH = 100;

    // Rewriting lastused on every request would double the write volume of a busy token.
    private static final long LAST_USED_REFRESH_SECONDS = 60;

    private final PersonalAccessTokenRepository repository;

    private final Clock clock;

    @Autowired
    public PersonalAccessTokenService(PersonalAccessTokenRepository repository) {
        this(repository, Clock.systemUTC());
    }

    PersonalAccessTokenService(PersonalAccessTokenRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public IssuedToken issue(String instId, String userId, String name, List<String> scopes,
                             Integer expiresInDays) {
        int days = expiresInDays == null ? DEFAULT_EXPIRY_DAYS : expiresInDays;
        if (days < 1) {
            throw new ValidationException("TOKEN_EXPIRY_INVALID",
                    "A personal access token must remain valid for at least one day");
        }
        if (days > MAX_EXPIRY_DAYS) {
            throw new ValidationException("TOKEN_EXPIRY_INVALID",
                    "A personal access token expires within " + MAX_EXPIRY_DAYS + " days");
        }
        String prefix = HexUtils.bytes2HexString(CryptoFacade.randomBytes(PREFIX_BYTES));
        String secret = HexUtils.bytes2HexString(CryptoFacade.randomBytes(SECRET_BYTES));
        Instant now = clock.instant();
        PersonalAccessToken token = new PersonalAccessToken(
                UUID.randomUUID().toString(),
                instId,
                userId,
                name.trim(),
                prefix,
                DigestUtils.sha256Hex(secret),
                scopes == null || scopes.isEmpty() ? null : String.join(" ", scopes),
                now.plus(days, ChronoUnit.DAYS),
                null,
                PersonalAccessTokenStatus.ACTIVE,
                now);
        repository.insert(token);
        return new IssuedToken(token, TOKEN_PREFIX + prefix + "_" + secret);
    }

    public TokenPage list(String instId, String userId, int page, int size) {
        return list(instId, userId, page, size, null, null);
    }

    public TokenPage list(String instId, String userId, int page, int size, String query,
                          String status) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String filterQuery = query(query);
        PersonalAccessTokenStatus filterStatus = status(status);
        long total = repository.countByUser(instId, userId, filterQuery, filterStatus);
        List<PersonalAccessToken> items = repository.pageByUser(
                instId, userId, filterQuery, filterStatus, safePage * safeSize, safeSize);
        return new TokenPage(items, safePage, safeSize, total);
    }

    public PersonalAccessToken revoke(String instId, String userId, String tokenId) {
        PersonalAccessToken token = repository.find(instId, userId, tokenId)
                .orElseThrow(() -> new NotFoundException("TOKEN_NOT_FOUND",
                        "Personal access token was not found: " + tokenId));
        if (token.status() == PersonalAccessTokenStatus.ACTIVE && !repository.revoke(
                instId, userId, tokenId)) {
            throw new NotFoundException("TOKEN_NOT_FOUND",
                    "Personal access token was not found: " + tokenId);
        }
        return token;
    }

    public Optional<PersonalAccessToken> verify(String presentedToken) {
        ParsedToken parsed = parse(presentedToken);
        if (parsed == null) {
            return Optional.empty();
        }
        PersonalAccessToken token = repository.findByPrefix(parsed.prefix()).orElse(null);
        if (token == null || !CryptoFacade.constantTimeEquals(
                token.tokenHash(), DigestUtils.sha256Hex(parsed.secret()))) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        if (token.status() != PersonalAccessTokenStatus.ACTIVE
                || token.expiresAt() == null || !token.expiresAt().isAfter(now)) {
            return Optional.empty();
        }
        if (token.lastUsed() == null
                || token.lastUsed().plusSeconds(LAST_USED_REFRESH_SECONDS).isBefore(now)) {
            repository.updateLastUsed(token.id(), now);
        }
        return Optional.of(token);
    }

    public static List<String> scopesOf(PersonalAccessToken token) {
        return StringUtils.isBlank(token.scopes())
                ? List.of() : List.of(token.scopes().split(" "));
    }

    private static String query(String value) {
        String query = StringUtils.trimToNull(value);
        if (query == null) {
            return null;
        }
        if (query.length() > MAX_QUERY_LENGTH) {
            throw new ValidationException("TOKEN_QUERY_TOO_LONG",
                    "The token search query must not exceed " + MAX_QUERY_LENGTH + " characters");
        }
        return query;
    }

    private static PersonalAccessTokenStatus status(String value) {
        String status = StringUtils.trimToNull(value);
        if (status == null) {
            return null;
        }
        try {
            return PersonalAccessTokenStatus.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("TOKEN_STATUS_INVALID",
                    "Token status must be ACTIVE or REVOKED but was "
                            + status.toUpperCase(Locale.ROOT), exception);
        }
    }

    private static ParsedToken parse(String presentedToken) {
        if (presentedToken == null || !presentedToken.startsWith(TOKEN_PREFIX)) {
            return null;
        }
        int separator = presentedToken.indexOf('_', TOKEN_PREFIX.length());
        if (separator < 0) {
            return null;
        }
        String prefix = presentedToken.substring(TOKEN_PREFIX.length(), separator);
        String secret = presentedToken.substring(separator + 1);
        if (prefix.isBlank() || secret.isBlank()) {
            return null;
        }
        return new ParsedToken(prefix, secret);
    }

    public record IssuedToken(PersonalAccessToken token, String plaintext) {
    }

    public record TokenPage(List<PersonalAccessToken> items, int page, int size, long total) {
    }

    private record ParsedToken(String prefix, String secret) {
    }
}