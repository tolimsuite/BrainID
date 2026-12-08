package cn.tolim.brainid.core.lifecycle.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Instant;

import cn.tolim.brainid.core.lifecycle.LifecyclePostgresTestSupport;
import cn.tolim.brainid.core.lifecycle.domain.AccountToken;
import cn.tolim.brainid.core.lifecycle.domain.Invitation;
import cn.tolim.brainid.core.lifecycle.domain.InvitationStatus;
import cn.tolim.brainid.core.lifecycle.domain.PasswordHistoryEntry;
import cn.tolim.brainid.core.lifecycle.domain.TokenPurpose;
import cn.tolim.brainid.core.lifecycle.domain.TokenStatus;
import org.apache.ibatis.exceptions.PersistenceException;
import org.junit.jupiter.api.Test;

class MybatisLifecycleRepositoriesIntegrationTest extends LifecyclePostgresTestSupport {

    @Test
    void invitationRoundTripMarksUsedOnce() {
        long accountId = createAccount("alice");
        Instant expiresAt = clock.instant().plus(TTL);

        Invitation created = invitations.create(
                accountId, "alice@example.com", "invitation-hash", expiresAt, clock.instant());

        assertThat(created.id()).isPositive();
        assertThat(created.version()).isZero();
        assertThat(created.status()).isEqualTo(InvitationStatus.ACTIVE);
        assertThat(created.statusAt(clock.instant())).isEqualTo(InvitationStatus.ACTIVE);
        assertThat(invitations.findByTokenHash("invitation-hash").orElseThrow()).isEqualTo(created);

        assertThat(invitations.markUsed(created.id(), clock.instant())).isTrue();
        assertThat(invitations.markUsed(created.id(), clock.instant())).isFalse();

        Invitation used = invitations.findByTokenHash("invitation-hash").orElseThrow();
        assertThat(used.status()).isEqualTo(InvitationStatus.USED);
        assertThat(used.statusAt(clock.instant())).isEqualTo(InvitationStatus.USED);
        assertThat(used.usedAt()).isEqualTo(clock.instant());
        assertThat(used.version()).isEqualTo(1);
    }

    @Test
    void invitationRoundTripReportsExpiryAtTheBoundary() {
        long accountId = createAccount("alice");
        Invitation created = invitations.create(
                accountId, "alice@example.com", "expiring-hash", clock.instant().plus(TTL), clock.instant());

        assertThat(created.statusAt(created.expiresAt().minusMillis(1))).isEqualTo(InvitationStatus.ACTIVE);
        assertThat(created.statusAt(created.expiresAt())).isEqualTo(InvitationStatus.EXPIRED);
    }

    @Test
    void accountTokenLookupIsScopedByPurpose() {
        long accountId = createAccount("alice");

        AccountToken created = accountTokens.create(
                accountId, TokenPurpose.RESET_PASSWORD, "token-hash", clock.instant().plus(TTL), clock.instant());

        assertThat(created.id()).isPositive();
        assertThat(created.version()).isZero();
        assertThat(created.statusAt(clock.instant())).isEqualTo(TokenStatus.ACTIVE);
        assertThat(accountTokens.findByHashAndPurpose("token-hash", TokenPurpose.RESET_PASSWORD))
                .contains(created);
        assertThat(accountTokens.findByHashAndPurpose("token-hash", TokenPurpose.VERIFY_EMAIL)).isEmpty();

        assertThat(accountTokens.markUsed(created.id(), clock.instant())).isTrue();
        assertThat(accountTokens.markUsed(created.id(), clock.instant())).isFalse();

        AccountToken used = accountTokens.findByHashAndPurpose("token-hash", TokenPurpose.RESET_PASSWORD).orElseThrow();
        assertThat(used.usedAt()).isEqualTo(clock.instant());
        assertThat(used.version()).isEqualTo(1);
        assertThat(used.statusAt(clock.instant())).isEqualTo(TokenStatus.USED);
    }

    @Test
    void passwordHistoryKeepsTheNewestEntries() {
        long accountId = createAccount("alice");
        passwordHistory.append(accountId, "hash-a", clock.instant());
        passwordHistory.append(accountId, "hash-b", clock.instant().plusSeconds(1));
        passwordHistory.append(accountId, "hash-c", clock.instant().plusSeconds(2));

        assertThat(passwordHistory.recent(accountId, 2))
                .extracting(PasswordHistoryEntry::passwordHash)
                .containsExactly("hash-c", "hash-b");
        assertThat(passwordHistory.recent(accountId, 10)).hasSize(3);

        assertThat(passwordHistory.trim(accountId, 1)).isEqualTo(2);

        assertThat(passwordHistory.recent(accountId, 10))
                .extracting(PasswordHistoryEntry::passwordHash)
                .containsExactly("hash-c");
    }

    @Test
    void purgesOnlyExpiredUnusedTokens() {
        long accountId = createAccount("alice");
        Instant now = clock.instant();
        invitations.create(
                accountId, "alice@example.com", "expired-unused", now.minusSeconds(1), now.minusSeconds(3600));
        Invitation expiredUsed = invitations.create(
                accountId, "alice@example.com", "expired-used", now.minusSeconds(1), now.minusSeconds(3600));
        invitations.markUsed(expiredUsed.id(), now.minusSeconds(1800));
        invitations.create(accountId, "alice@example.com", "active-invitation", now.plusSeconds(3600), now);
        accountTokens.create(
                accountId, TokenPurpose.RESET_PASSWORD, "expired-token", now.minusSeconds(1), now.minusSeconds(3600));
        accountTokens.create(
                accountId, TokenPurpose.RESET_PASSWORD, "active-token", now.plusSeconds(3600), now);

        assertThat(invitations.purgeExpired(now)).isEqualTo(1);
        assertThat(accountTokens.purgeExpired(now)).isEqualTo(1);

        assertThat(invitations.findByTokenHash("expired-unused")).isEmpty();
        assertThat(invitations.findByTokenHash("expired-used")).isPresent();
        assertThat(invitations.findByTokenHash("active-invitation")).isPresent();
        assertThat(accountTokens.findByHashAndPurpose("expired-token", TokenPurpose.RESET_PASSWORD)).isEmpty();
        assertThat(accountTokens.findByHashAndPurpose("active-token", TokenPurpose.RESET_PASSWORD)).isPresent();
    }

    @Test
    void rejectsDuplicateInvitationTokenHash() {
        long accountId = createAccount("alice");
        Instant expiresAt = clock.instant().plus(TTL);
        invitations.create(accountId, "alice@example.com", "duplicate-hash", expiresAt, clock.instant());

        assertThatExceptionOfType(PersistenceException.class)
                .isThrownBy(() -> invitations.create(
                        accountId, "bob@example.com", "duplicate-hash", expiresAt, clock.instant()));
    }

    @Test
    void rejectsTokensForMissingAccounts() {
        Instant expiresAt = clock.instant().plus(TTL);

        assertThatExceptionOfType(PersistenceException.class)
                .isThrownBy(() -> invitations.create(
                        999_999L, "ghost@example.com", "orphan-invitation", expiresAt, clock.instant()));
        assertThatExceptionOfType(PersistenceException.class)
                .isThrownBy(() -> accountTokens.create(
                        999_999L, TokenPurpose.RESET_PASSWORD, "orphan-token", expiresAt, clock.instant()));
        assertThatExceptionOfType(PersistenceException.class)
                .isThrownBy(() -> passwordHistory.append(999_999L, "orphan-hash", clock.instant()));
    }
}