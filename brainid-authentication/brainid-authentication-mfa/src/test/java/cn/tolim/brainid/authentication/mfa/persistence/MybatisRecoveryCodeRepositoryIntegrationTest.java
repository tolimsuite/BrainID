package cn.tolim.brainid.authentication.mfa.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import cn.tolim.brainid.authentication.mfa.MfaPostgresTestSupport;
import cn.tolim.brainid.authentication.mfa.domain.RecoveryCode;
import org.apache.ibatis.exceptions.PersistenceException;
import org.junit.jupiter.api.Test;

class MybatisRecoveryCodeRepositoryIntegrationTest extends MfaPostgresTestSupport {

    @Test
    void createsAndMarksACodeUsedOnce() {
        long accountId = createAccount("alice");

        RecoveryCode created = recoveryCodes.create(accountId, "hash-a", NOW);

        assertThat(created.id()).isPositive();
        assertThat(created.accountId()).isEqualTo(accountId);
        assertThat(created.codeHash()).isEqualTo("hash-a");
        assertThat(created.usedAt()).isNull();
        assertThat(created.version()).isZero();
        assertThat(created.createdAt()).isEqualTo(NOW);
        assertThat(recoveryCodes.countUnused(accountId)).isEqualTo(1);

        assertThat(recoveryCodes.markUsed(accountId, "hash-a", NOW.plusSeconds(5))).isTrue();
        assertThat(recoveryCodes.markUsed(accountId, "hash-a", NOW.plusSeconds(5))).isFalse();

        assertThat(recoveryCodes.countUnused(accountId)).isZero();
        assertThat(usedAt("hash-a")).contains(NOW.plusSeconds(5));
    }

    @Test
    void scopesMarkUsedToTheOwningAccount() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        recoveryCodes.create(alice, "hash-a", NOW);

        assertThat(recoveryCodes.markUsed(bob, "hash-a", NOW)).isFalse();
        assertThat(recoveryCodes.countUnused(alice)).isEqualTo(1);
    }

    @Test
    void deletesOnlyTheCodesOfTheGivenAccount() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        recoveryCodes.create(alice, "hash-a", NOW);
        recoveryCodes.create(alice, "hash-b", NOW);
        recoveryCodes.create(bob, "hash-c", NOW);

        assertThat(recoveryCodes.deleteByAccountId(alice)).isEqualTo(2);

        assertThat(recoveryCodes.countUnused(alice)).isZero();
        assertThat(recoveryCodes.countUnused(bob)).isEqualTo(1);
        assertThat(countRecoveryCodeRows()).isEqualTo(1);
    }

    @Test
    void rejectsDuplicateCodeHashes() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        recoveryCodes.create(alice, "duplicate-hash", NOW);

        assertThatExceptionOfType(PersistenceException.class)
                .isThrownBy(() -> recoveryCodes.create(bob, "duplicate-hash", NOW));
    }

    @Test
    void rejectsCodesForUnknownAccounts() {
        assertThatExceptionOfType(PersistenceException.class)
                .isThrownBy(() -> recoveryCodes.create(999_999L, "orphan-hash", NOW));
        assertThat(countRecoveryCodeRows()).isZero();
    }
}