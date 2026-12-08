package cn.tolim.brainid.core.lifecycle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.core.identity.domain.PasswordCredential;
import cn.tolim.brainid.core.identity.error.IdentityErrorCodes;
import cn.tolim.brainid.core.lifecycle.LifecyclePostgresTestSupport;
import cn.tolim.brainid.core.lifecycle.domain.PasswordHistoryEntry;
import cn.tolim.brainid.core.lifecycle.error.LifecycleErrorCodes;
import org.junit.jupiter.api.Test;

class AccountLifecycleServicePasswordIntegrationTest extends LifecyclePostgresTestSupport {

    @Test
    void changesPasswordAndRecordsHistory() {
        long accountId = createAccountWithPassword("alice", PASSWORD);

        service.changePassword(accountId, PASSWORD, NEW_PASSWORD);

        assertThat(passwordMatches(accountId, NEW_PASSWORD)).isTrue();
        assertThat(passwordMatches(accountId, PASSWORD)).isFalse();
        List<PasswordHistoryEntry> history = passwordHistory.recent(accountId, 10);
        assertThat(history).hasSize(1);
        assertThat(history.getFirst().accountId()).isEqualTo(accountId);
        assertThat(history.getFirst().createdAt()).isEqualTo(clock.instant());
        assertThat(crypto().passwordHasher().matches(NEW_PASSWORD, history.getFirst().passwordHash())).isTrue();
    }

    @Test
    void rejectsWrongCurrentPasswordWithoutTouchingHistory() {
        long accountId = createAccountWithPassword("alice", PASSWORD);

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> service.changePassword(accountId, "wrong current value", NEW_PASSWORD))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.CURRENT_PASSWORD_INCORRECT));
        assertThat(passwordMatches(accountId, PASSWORD)).isTrue();
        assertThat(passwordHistory.recent(accountId, 10)).isEmpty();
    }

    @Test
    void rejectsChangePasswordWithoutStoredCredential() {
        long accountId = createAccount("alice");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.changePassword(accountId, PASSWORD, NEW_PASSWORD))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.PASSWORD_CREDENTIAL_NOT_FOUND));
        assertThat(passwordHistory.recent(accountId, 10)).isEmpty();
    }

    @Test
    void rejectsReusingTheCurrentPassword() {
        long accountId = createAccountWithPassword("alice", PASSWORD);

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.changePassword(accountId, PASSWORD, PASSWORD))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.PASSWORD_REUSED));
        assertThat(passwordHistory.recent(accountId, 10)).isEmpty();
    }

    @Test
    void resetsPasswordWithoutCurrentPasswordAsAdministrator() {
        long accountId = createAccountWithPassword("alice", PASSWORD);

        service.adminResetPassword(accountId, NEW_PASSWORD);

        assertThat(passwordMatches(accountId, NEW_PASSWORD)).isTrue();
        assertThat(passwordMatches(accountId, PASSWORD)).isFalse();
        assertThat(passwordHistory.recent(accountId, 10)).hasSize(1);
    }

    @Test
    void rejectsReusedPasswordOnAdministratorReset() {
        long accountId = createAccountWithPassword("alice", PASSWORD);
        service.adminResetPassword(accountId, NEW_PASSWORD);

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.adminResetPassword(accountId, NEW_PASSWORD))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.PASSWORD_REUSED));
        assertThat(passwordMatches(accountId, NEW_PASSWORD)).isTrue();
    }

    @Test
    void rejectsAdministratorResetForMissingAccount() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.adminResetPassword(999_999L, NEW_PASSWORD))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(IdentityErrorCodes.ACCOUNT_NOT_FOUND));
    }

    @Test
    void rejectsChangePasswordForMissingAccount() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.changePassword(999_999L, PASSWORD, NEW_PASSWORD))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(IdentityErrorCodes.ACCOUNT_NOT_FOUND));
    }

    @Test
    void trimsHistoryToConfiguredLength() {
        long accountId = createAccountWithPassword("alice", PASSWORD);
        String current = PASSWORD;
        for (String next : List.of(
                "second password value", "third password value", "fourth password value", "fifth password value")) {
            service.changePassword(accountId, current, next);
            current = next;
        }

        List<PasswordHistoryEntry> history = passwordHistory.recent(accountId, 100);

        assertThat(history).hasSize(HISTORY_LENGTH);
        assertThat(crypto().passwordHasher().matches(current, history.getFirst().passwordHash())).isTrue();
    }

    @Test
    void reportsPasswordExpiryFromCredentialUpdatedAt() {
        long accountId = createAccountWithPassword("alice", PASSWORD);
        Instant updatedAt = identities.findPasswordCredential(accountId).orElseThrow().updatedAt();

        assertThat(service.passwordExpired(accountId, updatedAt)).isFalse();
        assertThat(service.passwordExpired(accountId, updatedAt.plus(POLICY.maxAge()).minusMillis(1))).isFalse();
        assertThat(service.passwordExpired(accountId, updatedAt.plus(POLICY.maxAge()))).isTrue();
        assertThat(service.passwordExpired(accountId, updatedAt.plus(POLICY.maxAge()).plusSeconds(1))).isTrue();
    }

    @Test
    void reportsNoPasswordExpiryForAccountWithoutCredential() {
        long accountId = createAccount("alice");

        assertThat(service.passwordExpired(accountId, Instant.parse("2036-03-01T10:00:00Z"))).isFalse();
    }

    @Test
    void rejectsPasswordExpiryCheckForMissingAccount() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.passwordExpired(999_999L, clock.instant()))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(IdentityErrorCodes.ACCOUNT_NOT_FOUND));
    }

    @Test
    void keepsTheCredentialVersionIncrementing() {
        long accountId = createAccountWithPassword("alice", PASSWORD);
        PasswordCredential initial = identities.findPasswordCredential(accountId).orElseThrow();

        service.adminResetPassword(accountId, NEW_PASSWORD);

        PasswordCredential updated = identities.findPasswordCredential(accountId).orElseThrow();
        assertThat(updated.version()).isEqualTo(initial.version() + 1);
        assertThat(updated.updatedAt()).isAfterOrEqualTo(initial.updatedAt());
    }

    @Test
    void rejectsNullNowOnPasswordExpiryCheck() {
        long accountId = createAccountWithPassword("alice", PASSWORD);

        assertThatExceptionOfType(NullPointerException.class)
                .isThrownBy(() -> service.passwordExpired(accountId, null))
                .withMessage("now must not be null");
    }
}