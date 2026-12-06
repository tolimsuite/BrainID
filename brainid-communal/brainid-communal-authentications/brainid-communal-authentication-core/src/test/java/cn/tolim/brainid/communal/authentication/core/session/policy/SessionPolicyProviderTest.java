package cn.tolim.brainid.communal.authentication.core.session.policy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.BadSqlGrammarException;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SessionPolicyProviderTest {

    private SessionPolicyStore policyStore;
    private SessionPolicyProvider provider;

    @BeforeEach
    void setUp() {
        policyStore = mock(SessionPolicyStore.class);
        provider = new SessionPolicyProvider(policyStore, 5, 1800, 28800);
    }

    @Test
    void usesConfiguredDefaultsWhenTheInstitutionHasNoPolicy() {
        when(policyStore.findActive("inst-1")).thenReturn(Optional.empty());

        SessionPolicyProvider.Resolution resolution = provider.resolve("inst-1");

        assertThat(resolution.policy()).isEqualTo(new SessionPolicy(5, 1800, 28800));
        assertThat(resolution.stored()).isFalse();
    }

    @Test
    void usesConfiguredDefaultsWhenNoInstitutionIsKnown() {
        SessionPolicyProvider.Resolution resolution = provider.resolve(null);

        assertThat(resolution.policy().maxConcurrent()).isEqualTo(5);
        assertThat(resolution.stored()).isFalse();
    }

    @Test
    void storedPolicyOverridesTheConfiguredDefaults() {
        when(policyStore.findActive("inst-1")).thenReturn(Optional.of(policy(3, 600, 7200)));

        SessionPolicyProvider.Resolution resolution = provider.resolve("inst-1");

        assertThat(resolution.policy()).isEqualTo(new SessionPolicy(3, 600, 7200));
        assertThat(resolution.stored()).isTrue();
    }

    @Test
    void fallsBackToConfiguredDefaultsWhenThePolicyTableIsMissing() {
        when(policyStore.findActive("inst-1")).thenThrow(new BadSqlGrammarException(
                "findActive", "select 1", new SQLException("relation does not exist", "42P01")));

        SessionPolicyProvider.Resolution resolution = provider.resolve("inst-1");

        assertThat(resolution.policy()).isEqualTo(new SessionPolicy(5, 1800, 28800));
        assertThat(resolution.stored()).isFalse();
    }

    @Test
    void invalidateReloadsTheStoredPolicy() {
        when(policyStore.findActive("inst-1")).thenReturn(Optional.empty());
        assertThat(provider.policy("inst-1").maxConcurrent()).isEqualTo(5);

        when(policyStore.findActive("inst-1")).thenReturn(Optional.of(policy(2, 300, 3600)));
        assertThat(provider.policy("inst-1").maxConcurrent()).isEqualTo(5);

        provider.invalidate("inst-1");

        assertThat(provider.policy("inst-1").maxConcurrent()).isEqualTo(2);
    }

    private SessionPolicyRecord policy(int maxConcurrent, long idleTimeout, long absoluteTimeout) {
        return new SessionPolicyRecord("policy-1", "inst-1", maxConcurrent, idleTimeout,
                absoluteTimeout, 1, "admin", Instant.EPOCH, null, null);
    }
}