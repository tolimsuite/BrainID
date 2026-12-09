package cn.tolim.brainid.protocol.scim.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.http.BearerTokens;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.repository.AccountPage;
import cn.tolim.brainid.core.identity.repository.AccountSearch;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.core.token.domain.PersonalAccessToken;
import cn.tolim.brainid.core.token.service.PersonalAccessTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScimAuthenticatorTest {

    private static final long ACCOUNT_ID = 42L;
    private static final String RAW_TOKEN = "pat-raw-token";
    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");

    private final PersonalAccessTokenService personalAccessTokens = mock(PersonalAccessTokenService.class);
    private final FakeAccounts accounts = new FakeAccounts();
    private final ScimAuthenticator authenticator =
            new ScimAuthenticator(personalAccessTokens, accounts);

    @BeforeEach
    void setUp() {
        accounts.put(new Account(ACCOUNT_ID, "scim-client", "SCIM Client", AccountStatus.ACTIVE, NOW, NOW, 0));
    }

    @Test
    void rejectsMissingAuthorizationHeader() {
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> authenticator.authenticate(null))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.UNAUTHORIZED));
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> authenticator.authenticate("Basic abc"));
    }

    @Test
    void rejectsTokenRejectedByPersonalAccessTokenService() {
        when(personalAccessTokens.require(RAW_TOKEN))
                .thenThrow(new UnauthorizedException("PAT_INVALID", "personal access token is not valid"));

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN)));
    }

    @Test
    void rejectsTokenWithoutScimScope() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("read"));

        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN)))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.FORBIDDEN));
    }

    @Test
    void acceptsScimScopeCaseInsensitively() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("read", "SCIM"));

        ScimCaller caller = authenticator.authenticate(BearerTokens.header(RAW_TOKEN));

        assertThat(caller.accountId()).isEqualTo(ACCOUNT_ID);
    }

    @Test
    void rejectsTokenOfDisabledAccount() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("scim"));
        accounts.put(new Account(ACCOUNT_ID, "scim-client", "SCIM Client", AccountStatus.DISABLED, NOW, NOW, 1));

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN)));
    }

    private static PersonalAccessToken token(String... scopes) {
        return new PersonalAccessToken(
                1L, ACCOUNT_ID, "cli", "hash", List.of(scopes), NOW.plusSeconds(3600), null, null, 0, NOW);
    }

    private static final class FakeAccounts implements LocalAccountProvisioning {

        private final Map<Long, Account> accounts = new LinkedHashMap<>();

        private void put(Account account) {
            accounts.put(account.id(), account);
        }

        @Override
        public Optional<Account> findAccount(long id) {
            return Optional.ofNullable(accounts.get(id));
        }

        @Override
        public Optional<Account> findAccountByLoginName(LoginName loginName) {
            return accounts.values().stream()
                    .filter(account -> account.loginName().equals(loginName.value()))
                    .findFirst();
        }

        @Override
        public List<Account> findAccounts(Collection<Long> accountIds) {
            return accounts.values().stream().filter(account -> accountIds.contains(account.id())).toList();
        }

        @Override
        public AccountPage searchAccounts(AccountSearch search) {
            return AccountPage.empty();
        }

        @Override
        public Account createAccount(LoginName loginName, String displayName) {
            throw new UnsupportedOperationException("not used");
        }

        @Override
        public Account updateProfile(long accountId, String displayName) {
            throw new UnsupportedOperationException("not used");
        }

        @Override
        public Account updateStatus(long accountId, AccountStatus status) {
            throw new UnsupportedOperationException("not used");
        }
    }
}