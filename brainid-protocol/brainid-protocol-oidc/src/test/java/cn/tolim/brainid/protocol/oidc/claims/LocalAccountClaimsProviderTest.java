package cn.tolim.brainid.protocol.oidc.claims;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;

import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.communal.test.identity.InMemoryIdentityRepository;
import org.junit.jupiter.api.Test;

class LocalAccountClaimsProviderTest {

    private final InMemoryIdentityRepository accounts = new InMemoryIdentityRepository();
    private final LocalAccountClaimsProvider provider = new LocalAccountClaimsProvider(accounts);

    @Test
    void mapsAnActiveAccountToOidcClaims() {
        Account account = accounts.addAccount("alice", "Alice Doe", AccountStatus.ACTIVE);

        Map<String, Object> claims = provider.claims(Long.toString(account.id()));

        assertThat(claims).containsEntry("preferred_username", "alice")
                .containsEntry("name", "Alice Doe")
                .containsEntry("account_id", Long.toString(account.id()))
                .containsEntry("updated_at", account.updatedAt().getEpochSecond());
    }

    @Test
    void omitsNameWhenTheAccountHasNoDisplayName() {
        Account account = accounts.addAccount("alice", "  ", AccountStatus.ACTIVE);

        Map<String, Object> claims = provider.claims(Long.toString(account.id()));

        assertThat(claims).containsEntry("preferred_username", "alice")
                .doesNotContainKey("name");
    }

    @Test
    void omitsEveryClaimForADisabledAccount() {
        Account account = accounts.addAccount("alice", "Alice Doe", AccountStatus.DISABLED);

        assertThat(provider.claims(Long.toString(account.id()))).isEmpty();
    }

    @Test
    void returnsNoClaimsForAClientCredentialsSubject() {
        assertThat(provider.claims("reports-client")).isEmpty();
    }

    @Test
    void returnsNoClaimsForAnUnknownAccount() {
        assertThat(provider.claims("404")).isEmpty();
    }

    @Test
    void neverExposesCredentials() {
        Account account = accounts.addAccount("alice", "Alice Doe", AccountStatus.ACTIVE);
        accounts.setPasswordCredential(account.id(), "argon2id$stored-hash");

        Map<String, Object> claims = provider.claims(Long.toString(account.id()));

        assertThat(claims.values()).doesNotContain("argon2id$stored-hash");
        assertThat(claims.keySet()).doesNotContain("password", "password_hash", "passwordHash");
    }

    @Test
    void reportsTheUpdateTimeInEpochSeconds() {
        Account account = accounts.addAccount("alice", "Alice Doe", AccountStatus.ACTIVE);

        Map<String, Object> claims = provider.claims(Long.toString(account.id()));

        assertThat(claims.get("updated_at")).isInstanceOf(Long.class);
        assertThat(Instant.ofEpochSecond((Long) claims.get("updated_at")))
                .isEqualTo(account.updatedAt().truncatedTo(java.time.temporal.ChronoUnit.SECONDS));
    }
}