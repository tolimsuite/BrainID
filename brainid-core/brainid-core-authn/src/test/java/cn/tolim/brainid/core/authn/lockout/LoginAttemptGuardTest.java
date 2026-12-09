package cn.tolim.brainid.core.authn.lockout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import cn.tolim.brainid.core.authn.error.AccountLockedException;
import cn.tolim.brainid.core.authn.error.AuthnErrorCodes;
import org.junit.jupiter.api.Test;

class LoginAttemptGuardTest {

    private final InMemoryCache cache = new InMemoryCache();
    private final LockoutPolicy policy = new LockoutPolicy(3, Duration.ofMinutes(15));
    private final LoginAttemptGuard guard = new LoginAttemptGuard(cache, policy);

    @Test
    void countsFailuresUntilTheThreshold() {
        assertThat(guard.failures("user-1")).isZero();
        assertThat(guard.recordFailure("user-1")).isEqualTo(1);
        assertThat(guard.recordFailure("user-1")).isEqualTo(2);
        assertThat(guard.isLocked("user-1")).isFalse();

        assertThat(guard.recordFailure("user-1")).isEqualTo(3);
        assertThat(guard.isLocked("user-1")).isTrue();
        assertThat(guard.failures("user-1")).isEqualTo(3);
    }

    @Test
    void rejectsLockedAccount() {
        guard.recordFailure("user-1");
        guard.recordFailure("user-1");
        guard.recordFailure("user-1");

        assertThatExceptionOfType(AccountLockedException.class)
                .isThrownBy(() -> guard.ensureNotLocked("user-1"))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(AuthnErrorCodes.ACCOUNT_LOCKED);
                    assertThat(exception.getMessage()).isEqualTo("account is locked");
                });
    }

    @Test
    void allowsAccountBelowTheThreshold() {
        guard.recordFailure("user-1");
        guard.recordFailure("user-1");

        guard.ensureNotLocked("user-1");
    }

    @Test
    void clearsFailures() {
        guard.recordFailure("user-1");
        guard.recordFailure("user-1");
        guard.recordFailure("user-1");

        guard.clear("user-1");

        assertThat(guard.failures("user-1")).isZero();
        assertThat(guard.isLocked("user-1")).isFalse();
        assertThat(cache.exists(key("user-1"))).isFalse();
    }

    @Test
    void usesVersionedKeyWithConfiguredWindow() {
        guard.recordFailure("user-1");

        CacheKey key = key("user-1");
        assertThat(cache.exists(key)).isTrue();
        assertThat(cache.ttl(key)).isEqualTo(policy.window());
        assertThat(key.value()).isEqualTo("brainid:authn:login_failures:v1:user-1");
    }

    @Test
    void rejectsBlankAccountId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> guard.recordFailure(" "))
                .withMessage("accountId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> guard.failures(null))
                .withMessage("accountId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> guard.clear(""))
                .withMessage("accountId must not be blank");
    }

    private static CacheKey key(String accountId) {
        return CacheKey.versioned(1, "authn", "login_failures", accountId);
    }
}