package cn.tolim.brainid.core.lifecycle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import cn.tolim.brainid.core.authn.error.AuthnErrorCodes;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.core.identity.error.IdentityErrorCodes;
import cn.tolim.brainid.core.lifecycle.LifecyclePostgresTestSupport;
import cn.tolim.brainid.core.lifecycle.domain.Invitation;
import cn.tolim.brainid.core.lifecycle.domain.InvitationStatus;
import cn.tolim.brainid.core.lifecycle.domain.IssuedToken;
import cn.tolim.brainid.core.lifecycle.error.LifecycleErrorCodes;
import org.junit.jupiter.api.Test;

class AccountLifecycleServiceInvitationIntegrationTest extends LifecyclePostgresTestSupport {

    @Test
    void issuesRawInvitationTokenAndStoresOnlyItsHash() {
        long accountId = createAccount("alice");

        IssuedToken issued = service.invite(accountId, " Alice@Example.com ", TTL);

        assertThat(issued.rawToken()).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(issued.expiresAt()).isEqualTo(clock.instant().plus(TTL));
        assertThat(issued.toString()).doesNotContain(issued.rawToken());
        Invitation stored = invitations.findByTokenHash(tokenHash(issued.rawToken())).orElseThrow();
        assertThat(stored.accountId()).isEqualTo(accountId);
        assertThat(stored.email()).isEqualTo("Alice@Example.com");
        assertThat(stored.tokenHash()).isEqualTo(tokenHash(issued.rawToken()));
        assertThat(stored.tokenHash()).isNotEqualTo(issued.rawToken());
        assertThat(stored.status()).isEqualTo(InvitationStatus.ACTIVE);
        assertThat(stored.usedAt()).isNull();
        assertThat(stored.expiresAt()).isEqualTo(issued.expiresAt());
        assertThat(stored.createdAt()).isEqualTo(clock.instant());
        assertThat(countInvitationRowsWithTokenHash(issued.rawToken())).isZero();
        assertThat(countInvitationRowsWithTokenHash(tokenHash(issued.rawToken()))).isOne();
    }

    @Test
    void acceptsInvitationOnceAndBurnsTheToken() {
        long accountId = createAccount("alice");
        IssuedToken issued = service.invite(accountId, "alice@example.com", TTL);

        service.acceptInvitation(issued.rawToken(), NEW_PASSWORD);

        assertThat(passwordMatches(accountId, NEW_PASSWORD)).isTrue();
        Invitation stored = invitations.findByTokenHash(tokenHash(issued.rawToken())).orElseThrow();
        assertThat(stored.status()).isEqualTo(InvitationStatus.USED);
        assertThat(stored.usedAt()).isEqualTo(clock.instant());
        assertThat(stored.updatedAt()).isEqualTo(clock.instant());
        assertThat(stored.version()).isEqualTo(1);
        assertThat(passwordHistory.recent(accountId, 10)).hasSize(1);

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> service.acceptInvitation(issued.rawToken(), "another password value"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.INVITATION_TOKEN_USED));
        assertThat(passwordMatches(accountId, NEW_PASSWORD)).isTrue();
    }

    @Test
    void rejectsExpiredInvitation() {
        long accountId = createAccount("alice");
        IssuedToken issued = service.invite(accountId, "alice@example.com", TTL);
        clock.advance(TTL);

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> service.acceptInvitation(issued.rawToken(), NEW_PASSWORD))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.INVITATION_TOKEN_EXPIRED));
        assertThat(identities.findPasswordCredential(accountId)).isEmpty();
        assertThat(passwordHistory.recent(accountId, 10)).isEmpty();
    }

    @Test
    void rejectsUnknownInvitationToken() {
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> service.acceptInvitation("unknown-invitation-token", NEW_PASSWORD))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.INVITATION_TOKEN_INVALID));
    }

    @Test
    void keepsInvitationUsableWhenThePasswordViolatesPolicy() {
        long accountId = createAccount("alice");
        IssuedToken issued = service.invite(accountId, "alice@example.com", TTL);

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.acceptInvitation(issued.rawToken(), "short"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(AuthnErrorCodes.PASSWORD_TOO_SHORT));
        assertThat(invitations.findByTokenHash(tokenHash(issued.rawToken())).orElseThrow().status())
                .isEqualTo(InvitationStatus.ACTIVE);
        assertThat(passwordHistory.recent(accountId, 10)).isEmpty();

        service.acceptInvitation(issued.rawToken(), NEW_PASSWORD);

        assertThat(passwordMatches(accountId, NEW_PASSWORD)).isTrue();
    }

    @Test
    void rejectsReuseOfTheCurrentPasswordOnAcceptance() {
        long accountId = createAccountWithPassword("alice", PASSWORD);
        IssuedToken issued = service.invite(accountId, "alice@example.com", TTL);

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.acceptInvitation(issued.rawToken(), PASSWORD))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(LifecycleErrorCodes.PASSWORD_REUSED));
        assertThat(passwordMatches(accountId, PASSWORD)).isTrue();
        assertThat(invitations.findByTokenHash(tokenHash(issued.rawToken())).orElseThrow().status())
                .isEqualTo(InvitationStatus.ACTIVE);
    }

    @Test
    void rejectsInvitationForMissingAccount() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> service.invite(999_999L, "alice@example.com", TTL))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(IdentityErrorCodes.ACCOUNT_NOT_FOUND));
    }

    @Test
    void rejectsBlankEmail() {
        long accountId = createAccount("alice");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.invite(accountId, "  ", TTL))
                .withMessage("email must not be blank");
    }

    @Test
    void rejectsNonPositiveInvitationTtl() {
        long accountId = createAccount("alice");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.invite(accountId, "alice@example.com", Duration.ZERO))
                .withMessage("ttl must be positive but was PT0S");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.invite(accountId, "alice@example.com", Duration.ofSeconds(-1)))
                .withMessageContaining("ttl must be positive");
    }
}