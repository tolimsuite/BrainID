package cn.tolim.brainid.protocol.scim.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
import cn.tolim.brainid.protocol.scim.error.ScimException;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantMember;
import cn.tolim.brainid.core.tenant.domain.TenantMemberStatus;
import cn.tolim.brainid.core.tenant.domain.TenantProfile;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
import cn.tolim.brainid.core.tenant.repository.TenantMemberRepository;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.core.token.domain.PersonalAccessToken;
import cn.tolim.brainid.core.token.service.PersonalAccessTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScimAuthenticatorTest {

    private static final long ACCOUNT_ID = 42L;
    private static final long ACME_ID = 7L;
    private static final long GLOBEX_ID = 8L;
    private static final String RAW_TOKEN = "pat-raw-token";
    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");

    private final PersonalAccessTokenService personalAccessTokens = mock(PersonalAccessTokenService.class);
    private final FakeAccounts accounts = new FakeAccounts();
    private final FakeTenants tenants = new FakeTenants();
    private final FakeTenantMembers tenantMembers = new FakeTenantMembers();
    private final ScimAuthenticator authenticator =
            new ScimAuthenticator(personalAccessTokens, accounts, tenants, tenantMembers);

    @BeforeEach
    void setUp() {
        accounts.put(new Account(ACCOUNT_ID, "scim-client", "SCIM Client", AccountStatus.ACTIVE, NOW, NOW, 0));
        tenants.put(ACME_ID, "acme", TenantStatus.ACTIVE);
        tenants.put(GLOBEX_ID, "globex", TenantStatus.ACTIVE);
        tenantMembers.add(ACME_ID, ACCOUNT_ID, TenantMemberStatus.ACTIVE);
    }

    @Test
    void rejectsMissingAuthorizationHeader() {
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> authenticator.authenticate(null, null))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.UNAUTHORIZED));
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> authenticator.authenticate("Basic abc", null));
    }

    @Test
    void rejectsTokenRejectedByPersonalAccessTokenService() {
        when(personalAccessTokens.require(RAW_TOKEN))
                .thenThrow(new UnauthorizedException("PAT_INVALID", "personal access token is not valid"));

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN), null));
    }

    @Test
    void rejectsTokenWithoutScimScope() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("read"));

        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN), null))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.FORBIDDEN));
    }

    @Test
    void acceptsScimScopeCaseInsensitively() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("read", "SCIM"));

        ScimCaller caller = authenticator.authenticate(BearerTokens.header(RAW_TOKEN), null);

        assertThat(caller.accountId()).isEqualTo(ACCOUNT_ID);
        assertThat(caller.tenantId()).isEqualTo(ACME_ID);
    }

    @Test
    void rejectsTokenOfDisabledAccount() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("scim"));
        accounts.put(new Account(ACCOUNT_ID, "scim-client", "SCIM Client", AccountStatus.DISABLED, NOW, NOW, 1));

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN), null));
    }

    @Test
    void rejectsAccountWithoutActiveMembership() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("scim"));
        tenantMembers.disable(ACME_ID, ACCOUNT_ID);

        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN), null))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.TENANT_REQUIRED);
                    assertThat(exception.type().scimType()).isEqualTo("invalidValue");
                });
    }

    @Test
    void rejectsAmbiguousMembershipsWithoutTenantHeader() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("scim"));
        tenantMembers.add(GLOBEX_ID, ACCOUNT_ID, TenantMemberStatus.ACTIVE);

        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN), null))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.TENANT_REQUIRED));
    }

    @Test
    void resolvesTenantFromHeaderWhenAccountIsMember() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("scim"));
        tenantMembers.add(GLOBEX_ID, ACCOUNT_ID, TenantMemberStatus.ACTIVE);

        ScimCaller caller = authenticator.authenticate(BearerTokens.header(RAW_TOKEN), "globex");

        assertThat(caller.tenantId()).isEqualTo(GLOBEX_ID);
    }

    @Test
    void rejectsTenantHeaderWhenAccountIsNotMember() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("scim"));

        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN), "globex"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.TENANT_FORBIDDEN));
    }

    @Test
    void rejectsUnknownOrDisabledTenantHeader() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("scim"));
        tenants.put(GLOBEX_ID, "globex", TenantStatus.DISABLED);
        tenantMembers.add(GLOBEX_ID, ACCOUNT_ID, TenantMemberStatus.ACTIVE);

        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN), "initech"));
        assertThatExceptionOfType(ForbiddenException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN), "globex"));
    }

    @Test
    void rejectsMalformedTenantHeader() {
        when(personalAccessTokens.require(RAW_TOKEN)).thenReturn(token("scim"));

        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> authenticator.authenticate(BearerTokens.header(RAW_TOKEN), "A B"))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_VALUE));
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

    private static final class FakeTenants implements TenantRepository {

        private final Map<Long, Tenant> tenants = new LinkedHashMap<>();

        private void put(long id, String code, TenantStatus status) {
            tenants.put(id, new Tenant(id, TenantCode.of(code), code, status, NOW, NOW, 0));
        }

        @Override
        public Optional<Tenant> findById(long id) {
            return Optional.ofNullable(tenants.get(id));
        }

        @Override
        public Optional<Tenant> findByCode(TenantCode code) {
            return tenants.values().stream()
                    .filter(tenant -> tenant.code().value().equals(code.value().toLowerCase(Locale.ROOT)))
                    .findFirst();
        }

        @Override
        public Tenant create(TenantCode code, String name) {
            throw new UnsupportedOperationException("not used");
        }

        @Override
        public Tenant update(long id, String name, TenantStatus status) {
            throw new UnsupportedOperationException("not used");
        }

        @Override
        public Optional<TenantProfile> findProfile(long tenantId) {
            throw new UnsupportedOperationException("not used");
        }

        @Override
        public TenantProfile updateProfile(
                long tenantId,
                Map<String, Object> branding,
                Map<String, Object> settings,
                Map<String, Object> quota) {
            throw new UnsupportedOperationException("not used");
        }
    }

    private static final class FakeTenantMembers implements TenantMemberRepository {

        private final List<TenantMember> members = new ArrayList<>();

        private void add(long tenantId, long accountId, TenantMemberStatus status) {
            members.add(new TenantMember(
                    members.size() + 1L, tenantId, accountId, status, 0, NOW, NOW));
        }

        private void disable(long tenantId, long accountId) {
            members.replaceAll(member -> member.tenantId() == tenantId && member.accountId() == accountId
                    ? new TenantMember(
                            member.id(), tenantId, accountId, TenantMemberStatus.DISABLED,
                            member.version(), member.createdAt(), member.updatedAt())
                    : member);
        }

        @Override
        public Optional<TenantMember> findByTenantAndAccount(long tenantId, long accountId) {
            return members.stream()
                    .filter(member -> member.tenantId() == tenantId && member.accountId() == accountId)
                    .findFirst();
        }

        @Override
        public List<TenantMember> listByTenant(long tenantId) {
            return members.stream().filter(member -> member.tenantId() == tenantId).toList();
        }

        @Override
        public List<TenantMember> listByAccount(long accountId) {
            return members.stream().filter(member -> member.accountId() == accountId).toList();
        }

        @Override
        public TenantMember add(long tenantId, long accountId) {
            throw new UnsupportedOperationException("not used");
        }

        @Override
        public void remove(long tenantId, long accountId) {
            throw new UnsupportedOperationException("not used");
        }

        @Override
        public TenantMember updateStatus(long tenantId, long accountId, TenantMemberStatus status) {
            throw new UnsupportedOperationException("not used");
        }
    }
}