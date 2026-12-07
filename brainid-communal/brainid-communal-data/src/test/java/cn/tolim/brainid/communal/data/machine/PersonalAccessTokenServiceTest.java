package cn.tolim.brainid.communal.data.machine;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PersonalAccessTokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private static final String INST_ID = "inst-1";

    private static final String USER_ID = "user-1";

    private PersonalAccessTokenRepository repository;

    private PersonalAccessTokenService service;

    @BeforeEach
    void setUp() {
        repository = mock(PersonalAccessTokenRepository.class);
        service = new PersonalAccessTokenService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void issueReturnsPrefixedPlaintextAndStoresOnlyTheHash() {
        PersonalAccessTokenService.IssuedToken issued = service.issue(INST_ID, USER_ID,
                "  ci token  ", List.of("read", "write"), null);

        String plaintext = issued.plaintext();
        assertThat(plaintext).startsWith(PersonalAccessTokenService.TOKEN_PREFIX);
        int separator = plaintext.indexOf('_', PersonalAccessTokenService.TOKEN_PREFIX.length());
        String prefix = plaintext.substring(PersonalAccessTokenService.TOKEN_PREFIX.length(),
                separator);
        String secret = plaintext.substring(separator + 1);

        ArgumentCaptor<PersonalAccessToken> captured =
                ArgumentCaptor.forClass(PersonalAccessToken.class);
        verify(repository).insert(captured.capture());
        PersonalAccessToken stored = captured.getValue();
        assertThat(stored.tokenPrefix()).isEqualTo(prefix);
        assertThat(stored.tokenHash())
                .isEqualTo(DigestUtils.sha256Hex(secret))
                .isNotEqualTo(secret)
                .doesNotContain(secret);
        assertThat(stored.instId()).isEqualTo(INST_ID);
        assertThat(stored.userId()).isEqualTo(USER_ID);
        assertThat(stored.name()).isEqualTo("ci token");
        assertThat(stored.scopes()).isEqualTo("read write");
        assertThat(stored.status()).isEqualTo(PersonalAccessTokenStatus.ACTIVE);
        assertThat(stored.expiresAt()).isEqualTo(NOW.plus(90, ChronoUnit.DAYS));
        assertThat(stored.createdDate()).isEqualTo(NOW);
        assertThat(stored.lastUsed()).isNull();
    }

    @Test
    void issueRejectsExpiryBeyondOneYear() {
        assertThatThrownBy(() -> service.issue(INST_ID, USER_ID, "ci", List.of(), 366))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("365")
                .hasFieldOrPropertyWithValue("code", "TOKEN_EXPIRY_INVALID");
        verify(repository, never()).insert(any());
    }

    @Test
    void issueAcceptsExpiryAtTheLimit() {
        PersonalAccessTokenService.IssuedToken issued =
                service.issue(INST_ID, USER_ID, "ci", List.of(), 365);

        assertThat(issued.token().expiresAt()).isEqualTo(NOW.plus(365, ChronoUnit.DAYS));
    }

    @Test
    void listClampsPageParametersAndPassesTheWindowToTheRepository() {
        when(repository.countByUser(INST_ID, USER_ID, null, null)).thenReturn(250L);
        when(repository.pageByUser(INST_ID, USER_ID, null, null, 200, 100))
                .thenReturn(List.of(token("hash", PersonalAccessTokenStatus.ACTIVE,
                        NOW.plusSeconds(60), null)));
        when(repository.pageByUser(INST_ID, USER_ID, null, null, 0, 1))
                .thenReturn(List.of());

        PersonalAccessTokenService.TokenPage page = service.list(INST_ID, USER_ID, 2, 500);
        PersonalAccessTokenService.TokenPage firstPage = service.list(INST_ID, USER_ID, -3, 0);

        assertThat(page.page()).isEqualTo(2);
        assertThat(page.size()).isEqualTo(100);
        assertThat(page.total()).isEqualTo(250);
        assertThat(page.items()).hasSize(1);
        assertThat(firstPage.page()).isZero();
        assertThat(firstPage.size()).isEqualTo(1);
        verify(repository).pageByUser(INST_ID, USER_ID, null, null, 200, 100);
        verify(repository).pageByUser(INST_ID, USER_ID, null, null, 0, 1);
    }

    @Test
    void listPassesTheTrimmedQueryAndParsedStatusToTheRepository() {
        when(repository.countByUser(INST_ID, USER_ID, "ci", PersonalAccessTokenStatus.REVOKED))
                .thenReturn(1L);
        when(repository.pageByUser(INST_ID, USER_ID, "ci", PersonalAccessTokenStatus.REVOKED,
                0, 20)).thenReturn(List.of(token("hash", PersonalAccessTokenStatus.REVOKED,
                NOW.plusSeconds(60), null)));

        PersonalAccessTokenService.TokenPage page = service.list(INST_ID, USER_ID, 0, 20,
                "  ci  ", " revoked ");

        assertThat(page.total()).isEqualTo(1);
        assertThat(page.items()).hasSize(1);
        verify(repository).countByUser(INST_ID, USER_ID, "ci",
                PersonalAccessTokenStatus.REVOKED);
        verify(repository).pageByUser(INST_ID, USER_ID, "ci",
                PersonalAccessTokenStatus.REVOKED, 0, 20);
    }

    @Test
    void listTreatsBlankFiltersAsAbsent() {
        service.list(INST_ID, USER_ID, 0, 20, "   ", "");

        verify(repository).countByUser(INST_ID, USER_ID, null, null);
        verify(repository).pageByUser(INST_ID, USER_ID, null, null, 0, 20);
    }

    @Test
    void listRejectsAnUnknownStatus() {
        assertThatThrownBy(() -> service.list(INST_ID, USER_ID, 0, 20, null, "expired"))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "TOKEN_STATUS_INVALID");
        verify(repository, never()).countByUser(anyString(), anyString(), any(), any());
    }

    @Test
    void listRejectsAnOverlongQuery() {
        assertThatThrownBy(() -> service.list(INST_ID, USER_ID, 0, 20, "x".repeat(101), null))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "TOKEN_QUERY_TOO_LONG");
        verify(repository, never()).countByUser(anyString(), anyString(), any(), any());
    }

    @Test
    void revokeReturnsTheRevokedToken() {
        PersonalAccessToken token = token("hash", PersonalAccessTokenStatus.ACTIVE,
                NOW.plusSeconds(60), null);
        when(repository.find(INST_ID, USER_ID, token.id())).thenReturn(Optional.of(token));
        when(repository.revoke(INST_ID, USER_ID, token.id())).thenReturn(true);

        PersonalAccessToken revoked = service.revoke(INST_ID, USER_ID, token.id());

        assertThat(revoked).isEqualTo(token);
        verify(repository).revoke(INST_ID, USER_ID, token.id());
    }

    @Test
    void revokeRejectsAnUnknownToken() {
        when(repository.find(INST_ID, USER_ID, "missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.revoke(INST_ID, USER_ID, "missing"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("missing")
                .hasFieldOrPropertyWithValue("code", "TOKEN_NOT_FOUND");
        verify(repository, never()).revoke(anyString(), anyString(), anyString());
    }

    @Test
    void verifyAcceptsAnActiveTokenWithTheMatchingSecret() {
        String secret = "secret-value";
        PersonalAccessToken token = token(DigestUtils.sha256Hex(secret),
                PersonalAccessTokenStatus.ACTIVE, NOW.plusSeconds(60), null);
        when(repository.findByPrefix(token.tokenPrefix())).thenReturn(Optional.of(token));

        Optional<PersonalAccessToken> verified =
                service.verify(presented(token.tokenPrefix(), secret));

        assertThat(verified).contains(token);
        verify(repository).updateLastUsed(token.id(), NOW);
    }

    @Test
    void verifyRejectsAnExpiredToken() {
        String secret = "secret-value";
        PersonalAccessToken token = token(DigestUtils.sha256Hex(secret),
                PersonalAccessTokenStatus.ACTIVE, NOW.minusSeconds(1), null);
        when(repository.findByPrefix(token.tokenPrefix())).thenReturn(Optional.of(token));

        assertThat(service.verify(presented(token.tokenPrefix(), secret))).isEmpty();
        verify(repository, never()).updateLastUsed(anyString(), any());
    }

    @Test
    void verifyRejectsARevokedToken() {
        String secret = "secret-value";
        PersonalAccessToken token = token(DigestUtils.sha256Hex(secret),
                PersonalAccessTokenStatus.REVOKED, NOW.plusSeconds(60), null);
        when(repository.findByPrefix(token.tokenPrefix())).thenReturn(Optional.of(token));

        assertThat(service.verify(presented(token.tokenPrefix(), secret))).isEmpty();
    }

    @Test
    void verifyRejectsATokenThatDoesNotCarryThePrefix() {
        assertThat(service.verify("bearer_token-value")).isEmpty();
        verify(repository, never()).findByPrefix(anyString());
    }

    @Test
    void verifyRejectsAnUnknownPrefix() {
        when(repository.findByPrefix("deadbeef")).thenReturn(Optional.empty());

        assertThat(service.verify("pat_deadbeef_secret-value")).isEmpty();
    }

    @Test
    void verifyRejectsATokenWhoseSecretDoesNotMatchTheHash() {
        PersonalAccessToken token = token(DigestUtils.sha256Hex("other-secret"),
                PersonalAccessTokenStatus.ACTIVE, NOW.plusSeconds(60), null);
        when(repository.findByPrefix(token.tokenPrefix())).thenReturn(Optional.of(token));

        assertThat(service.verify(presented(token.tokenPrefix(), "secret-value"))).isEmpty();
    }

    @Test
    void verifyDoesNotRewriteARecentLastUsedTimestamp() {
        String secret = "secret-value";
        PersonalAccessToken token = token(DigestUtils.sha256Hex(secret),
                PersonalAccessTokenStatus.ACTIVE, NOW.plusSeconds(60), NOW.minusSeconds(10));
        when(repository.findByPrefix(token.tokenPrefix())).thenReturn(Optional.of(token));

        assertThat(service.verify(presented(token.tokenPrefix(), secret))).contains(token);
        verify(repository, never()).updateLastUsed(anyString(), any());
    }

    @Test
    void scopesOfSplitsTheStoredScopeString() {
        assertThat(PersonalAccessTokenService.scopesOf(
                token("hash", PersonalAccessTokenStatus.ACTIVE, NOW, null, "read write admin")))
                .containsExactly("read", "write", "admin");
        assertThat(PersonalAccessTokenService.scopesOf(
                token("hash", PersonalAccessTokenStatus.ACTIVE, NOW, null, null))).isEmpty();
        assertThat(PersonalAccessTokenService.scopesOf(
                token("hash", PersonalAccessTokenStatus.ACTIVE, NOW, null, "  "))).isEmpty();
    }

    private static PersonalAccessToken token(String hash, PersonalAccessTokenStatus status,
                                             Instant expiresAt, Instant lastUsed) {
        return token(hash, status, expiresAt, lastUsed, "read write");
    }

    private static PersonalAccessToken token(String hash, PersonalAccessTokenStatus status,
                                             Instant expiresAt, Instant lastUsed, String scopes) {
        return new PersonalAccessToken("token-1", INST_ID, USER_ID, "ci", "abcd1234", hash,
                scopes, expiresAt, lastUsed, status, NOW);
    }

    private static String presented(String prefix, String secret) {
        return PersonalAccessTokenService.TOKEN_PREFIX + prefix + "_" + secret;
    }
}