package cn.tolim.brainid.core.lifecycle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.core.identity.error.IdentityErrorCodes;
import cn.tolim.brainid.core.lifecycle.LifecyclePostgresTestSupport;
import cn.tolim.brainid.core.lifecycle.domain.AccountToken;
import cn.tolim.brainid.core.lifecycle.domain.IssuedToken;
import cn.tolim.brainid.core.lifecycle.domain.TokenPurpose;
import cn.tolim.brainid.core.lifecycle.domain.TokenStatus;
import cn.tolim.brainid.core.lifecycle.error.LifecycleErrorCodes;
import org.junit.jupiter.api.Test;

class AccountLifecycleServiceTokenIntegrationTest extends LifecyclePostgresTestSupport {

    @Test
    void issuesPasswordResetTokenStoredOnlyAsHash() {
        long accountId = createAccountWithPassword("alice", PASSWORD);

        IssuedToken issued = service.requestPasswordReset(accountId, TTL);

        assertThat(issued.rawToken()).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(issued.expiresAt()).isEqualTo(clock.instant().plus(TTL));
        AccountToken stored = accountTokens
                .findByHashAndPurpose(tokenHash(issued.rawToken()), TokenPurpose.RESET_PASSWORD)
                .orElseThrow();
        assertThat(stored.accountId()).isEqualTo(accountId);
        assertThat(stored.tokenHash()).isEqualTo(tokenHash(issued.rawToken()));
        assertThat(stored.usedAt()).isNull();
        assertThat(stored.createdAt()).isEqualTo(clock.instant());
        assertThat(countAccountTokenRowsWithTokenHash(issued.rawToken())).isZero();
        assertThat(countAccountTokenRowsWithTokenHash(tokenHash(issued.rawToken()))).isOne();
    }

    @Test
    void resetsPasswordOnceAndBurnsTheToken() {
        long accountId = createAccountWithPassword("alice", PASSWORD);
        IssuedToken issued = service.requestPasswordReset(accountId, TTL);

        service.resetPassword(issued.rawToken(), NEW_PASSWORD);

        assertThat(passwordMatches(accountId, NEW_PASSWORD)).isTrue();
        assertThat(passwordMatches(accountId, PASSWORD)).isFalse();
        AccountToken stored = accountTokens
                .findByHashAndPurpose(tokenHash(issued.rawToken()), TokenPurpose.RESET_PASSWORD)
                .orElseThrow();
        assertThat(stored.usedAt()).isEqualTo(clock.instant());
        assertThat(stored.version()).isEqualTo(1);
        assertThat(passwordHistory.recent(accountId, 10)).hasSize(1);

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> service.resetPassword(issued.rawToken(), "replacement password value"))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.TOKEN_USED));
        assertThat(passwordMatches(accountId, NEW_PASSWORD)).isTrue();
    }

    @Test
    void rejectsExpiredPasswordResetToken() {
        long accountId = createAccountWithPassword("alice", PASSWORD);
        IssuedToken issued = service.requestPasswordReset(accountId, TTL);
        clock.advance(TTL);

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> service.resetPassword(issued.rawToken(), NEW_PASSWORD))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.TOKEN_EXPIRED));
        assertThat(passwordMatches(accountId, PASSWORD)).isTrue();
    }

    @Test
    void rejectsResetTokenUsedForAnotherPurpose() {
        long accountId = createAccount("alice");
        IssuedToken verification = service.issueVerification(accountId, TokenPurpose.VERIFY_EMAIL, TTL);

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> service.resetPassword(verification.rawToken(), NEW_PASSWORD))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.TOKEN_INVALID));
        assertThat(identities.findPasswordCredential(accountId)).isEmpty();

        service.verify(verification.rawToken(), TokenPurpose.VERIFY_EMAIL);

        AccountToken stored = accountTokens
                .findByHashAndPurpose(tokenHash(verification.rawToken()), TokenPurpose.VERIFY_EMAIL)
                .orElseThrow();
        assertThat(stored.usedAt()).isEqualTo(clock.instant());
    }

    @Test
    void rejectsUnknownPasswordResetToken() {
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> service.resetPassword("unknown-reset-token", NEW_PASSWORD))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.TOKEN_INVALID));
    }

    @Test
    void rejectsReuseOfAPasswordFromHistory() {
        long accountId = createAccountWithPassword("alice", PASSWORD);
        service.changePassword(accountId, PASSWORD, "second password value");
        service.changePassword(accountId, "second password value", NEW_PASSWORD);
        IssuedToken issued = service.requestPasswordReset(accountId, TTL);

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.resetPassword(issued.rawToken(), "second password value"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.PASSWORD_REUSED));
        assertThat(passwordMatches(accountId, NEW_PASSWORD)).isTrue();

        service.resetPassword(issued.rawToken(), "freshly chosen password");

        assertThat(passwordMatches(accountId, "freshly chosen password")).isTrue();
    }

    @Test
    void allowsPasswordOlderThanTheReuseWindow() {
        long accountId = createAccountWithPassword("alice", PASSWORD);
        service.changePassword(accountId, PASSWORD, "second password value");
        service.changePassword(accountId, "second password value", "third password value");
        service.changePassword(accountId, "third password value", "fourth password value");

        service.changePassword(accountId, "fourth password value", PASSWORD);

        assertThat(passwordMatches(accountId, PASSWORD)).isTrue();
    }

    @Test
    void issuesAndConsumesVerificationTokenOnce() {
        long accountId = createAccount("alice");
        IssuedToken issued = service.issueVerification(accountId, TokenPurpose.VERIFY_PHONE, TTL);

        service.verify(issued.rawToken(), TokenPurpose.VERIFY_PHONE);

        AccountToken stored = accountTokens
                .findByHashAndPurpose(tokenHash(issued.rawToken()), TokenPurpose.VERIFY_PHONE)
                .orElseThrow();
        assertThat(stored.usedAt()).isEqualTo(clock.instant());
        assertThat(stored.statusAt(clock.instant())).isEqualTo(TokenStatus.USED);

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> service.verify(issued.rawToken(), TokenPurpose.VERIFY_PHONE))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.TOKEN_USED));
    }

    @Test
    void rejectsVerificationTokenOfAnotherPurpose() {
        long accountId = createAccount("alice");
        IssuedToken issued = service.issueVerification(accountId, TokenPurpose.VERIFY_EMAIL, TTL);

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> service.verify(issued.rawToken(), TokenPurpose.VERIFY_PHONE))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.TOKEN_INVALID));

        AccountToken stored = accountTokens
                .findByHashAndPurpose(tokenHash(issued.rawToken()), TokenPurpose.VERIFY_EMAIL)
                .orElseThrow();
        assertThat(stored.statusAt(clock.instant())).isEqualTo(TokenStatus.ACTIVE);
    }

    @Test
    void rejectsExpiredVerificationToken() {
        long accountId = createAccount("alice");
        IssuedToken issued = service.issueVerification(accountId, TokenPurpose.VERIFY_EMAIL, TTL);
        clock.advance(TTL);

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> service.verify(issued.rawToken(), TokenPurpose.VERIFY_EMAIL))
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.TOKEN_EXPIRED));
    }

    @Test
    void rejectsVerificationForNonVerificationPurposes() {
        long accountId = createAccount("alice");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.issueVerification(accountId, TokenPurpose.RESET_PASSWORD, TTL))
                .withMessage("purpose must be VERIFY_EMAIL or VERIFY_PHONE but was RESET_PASSWORD");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.issueVerification(accountId, TokenPurpose.INVITATION_ACCEPT, TTL))
                .withMessageContaining("purpose must be VERIFY_EMAIL or VERIFY_PHONE");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.verify("some-token", TokenPurpose.RESET_PASSWORD))
                .withMessageContaining("purpose must be VERIFY_EMAIL or VERIFY_PHONE");
    }

    @Test
    void rejectsTokenOperationsForMissingAccount() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.requestPasswordReset(999_999L, TTL))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(IdentityErrorCodes.ACCOUNT_NOT_FOUND));
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.issueVerification(999_999L, TokenPurpose.VERIFY_EMAIL, TTL))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(IdentityErrorCodes.ACCOUNT_NOT_FOUND));
    }

    @Test
    void rejectsBlankRawToken() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.resetPassword(" ", NEW_PASSWORD))
                .withMessage("rawToken must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.verify("", TokenPurpose.VERIFY_EMAIL))
                .withMessage("rawToken must not be blank");
    }

    @Test
    void rejectsNonPositiveTokenTtl() {
        long accountId = createAccount("alice");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.requestPasswordReset(accountId, Duration.ofMillis(-1)))
                .withMessageContaining("ttl must be positive");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.issueVerification(accountId, TokenPurpose.VERIFY_EMAIL, Duration.ZERO))
                .withMessageContaining("ttl must be positive");
    }
}