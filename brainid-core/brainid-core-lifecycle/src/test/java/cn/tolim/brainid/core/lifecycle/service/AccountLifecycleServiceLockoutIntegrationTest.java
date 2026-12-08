package cn.tolim.brainid.core.lifecycle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import cn.tolim.brainid.core.lifecycle.LifecyclePostgresTestSupport;
import org.junit.jupiter.api.Test;

class AccountLifecycleServiceLockoutIntegrationTest extends LifecyclePostgresTestSupport {

    @Test
    void clearsTheCounterUnderTheHashedAndNormalizedLoginKey() {
        String hashedLoginKey = crypto().digests().sha256Hex("alice");
        loginAttemptGuard.recordFailure(hashedLoginKey);
        loginAttemptGuard.recordFailure(hashedLoginKey);
        loginAttemptGuard.recordFailure(hashedLoginKey);
        assertThat(loginAttemptGuard.isLocked(hashedLoginKey)).isTrue();

        service.clearLockout(" Alice ");

        assertThat(loginAttemptGuard.failures(hashedLoginKey)).isZero();
        assertThat(loginAttemptGuard.isLocked(hashedLoginKey)).isFalse();
    }

    @Test
    void leavesOtherLoginKeysUntouched() {
        String aliceKey = crypto().digests().sha256Hex("alice");
        String bobKey = crypto().digests().sha256Hex("bob");
        loginAttemptGuard.recordFailure(aliceKey);
        loginAttemptGuard.recordFailure(bobKey);
        loginAttemptGuard.recordFailure(bobKey);

        service.clearLockout("alice");

        assertThat(loginAttemptGuard.failures(aliceKey)).isZero();
        assertThat(loginAttemptGuard.failures(bobKey)).isEqualTo(2);
    }

    @Test
    void doesNotUseTheRawLoginNameAsKey() {
        loginAttemptGuard.recordFailure("alice");

        service.clearLockout("alice");

        assertThat(loginAttemptGuard.failures("alice")).isEqualTo(1);
    }

    @Test
    void rejectsBlankLoginName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.clearLockout(" "))
                .withMessageContaining("loginName must match");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.clearLockout(null))
                .withMessage("loginName must not be null");
    }
}