package cn.tolim.brainid.core.lifecycle.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import cn.tolim.brainid.core.authn.lockout.LoginAttemptGuard;
import cn.tolim.brainid.core.authn.password.PasswordPolicy;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.password.PasswordHasher;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.domain.PasswordCredential;
import cn.tolim.brainid.core.identity.error.IdentityErrorCodes;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.lifecycle.domain.AccountToken;
import cn.tolim.brainid.core.lifecycle.domain.Invitation;
import cn.tolim.brainid.core.lifecycle.domain.InvitationStatus;
import cn.tolim.brainid.core.lifecycle.domain.IssuedToken;
import cn.tolim.brainid.core.lifecycle.domain.PasswordHistoryEntry;
import cn.tolim.brainid.core.lifecycle.domain.PasswordLifecyclePolicy;
import cn.tolim.brainid.core.lifecycle.domain.TokenPurpose;
import cn.tolim.brainid.core.lifecycle.domain.TokenStatus;
import cn.tolim.brainid.core.lifecycle.error.LifecycleErrorCodes;
import cn.tolim.brainid.core.lifecycle.repository.AccountTokenRepository;
import cn.tolim.brainid.core.lifecycle.repository.InvitationRepository;
import cn.tolim.brainid.core.lifecycle.repository.PasswordHistoryRepository;

public final class AccountLifecycleService {

    private static final int TOKEN_BYTES = 32;

    private final LocalIdentityRepository identities;
    private final InvitationRepository invitations;
    private final AccountTokenRepository accountTokens;
    private final PasswordHistoryRepository passwordHistory;
    private final PasswordPolicy passwordPolicy;
    private final PasswordHasher passwordHasher;
    private final RandomTokens randomTokens;
    private final Digests digests;
    private final LoginAttemptGuard loginAttemptGuard;
    private final PasswordLifecyclePolicy passwordLifecyclePolicy;
    private final Clock clock;

    public AccountLifecycleService(
            LocalIdentityRepository identities,
            InvitationRepository invitations,
            AccountTokenRepository accountTokens,
            PasswordHistoryRepository passwordHistory,
            PasswordPolicy passwordPolicy,
            PasswordHasher passwordHasher,
            RandomTokens randomTokens,
            Digests digests,
            LoginAttemptGuard loginAttemptGuard,
            PasswordLifecyclePolicy passwordLifecyclePolicy,
            Clock clock) {
        this.identities = identities;
        this.invitations = invitations;
        this.accountTokens = accountTokens;
        this.passwordHistory = passwordHistory;
        this.passwordPolicy = passwordPolicy;
        this.passwordHasher = passwordHasher;
        this.randomTokens = randomTokens;
        this.digests = digests;
        this.loginAttemptGuard = loginAttemptGuard;
        this.passwordLifecyclePolicy = passwordLifecyclePolicy;
        this.clock = clock;
    }

    public IssuedToken invite(long accountId, String email, Duration ttl) {
        requireAccount(accountId);
        String recipient = requireEmail(email);
        PreparedToken token = prepareToken(ttl);
        invitations.create(accountId, recipient, token.tokenHash(), token.expiresAt(), token.issuedAt());
        return token.issued();
    }

    public void acceptInvitation(String rawToken, String newPassword) {
        Instant now = clock.instant();
        Invitation invitation = requireUsableInvitation(rawToken, now);
        applyNewPassword(invitation.accountId(), newPassword, now);
        if (!invitations.markUsed(invitation.id(), now)) {
            throw new ConflictException(
                    LifecycleErrorCodes.INVITATION_TOKEN_USED, "invitation token has already been used");
        }
    }

    public IssuedToken requestPasswordReset(long accountId, Duration ttl) {
        requireAccount(accountId);
        return issueAccountToken(accountId, TokenPurpose.RESET_PASSWORD, ttl);
    }

    public void resetPassword(String rawToken, String newPassword) {
        Instant now = clock.instant();
        AccountToken token = requireUsableToken(rawToken, TokenPurpose.RESET_PASSWORD, now);
        applyNewPassword(token.accountId(), newPassword, now);
        requireMarkedUsed(accountTokens.markUsed(token.id(), now));
    }

    public IssuedToken issueVerification(long accountId, TokenPurpose purpose, Duration ttl) {
        requireAccount(accountId);
        requireVerificationPurpose(purpose);
        return issueAccountToken(accountId, purpose, ttl);
    }

    public void verify(String rawToken, TokenPurpose purpose) {
        requireVerificationPurpose(purpose);
        Instant now = clock.instant();
        AccountToken token = requireUsableToken(rawToken, purpose, now);
        requireMarkedUsed(accountTokens.markUsed(token.id(), now));
    }

    public void changePassword(long accountId, String currentPassword, String newPassword) {
        requireAccount(accountId);
        requireNonBlank(currentPassword, "currentPassword");
        PasswordCredential credential = requirePasswordCredential(accountId);
        if (!passwordHasher.matches(currentPassword, credential.secretHash())) {
            throw new UnauthorizedException(
                    LifecycleErrorCodes.CURRENT_PASSWORD_INCORRECT, "current password is incorrect");
        }
        applyNewPassword(accountId, newPassword, clock.instant());
    }

    public void adminResetPassword(long accountId, String newPassword) {
        requireAccount(accountId);
        applyNewPassword(accountId, newPassword, clock.instant());
    }

    public void clearLockout(String loginName) {
        LoginName normalized = LoginName.of(loginName);
        loginAttemptGuard.clear(digests.sha256Hex(normalized.value()));
    }

    public boolean passwordExpired(long accountId, Instant now) {
        requireAccount(accountId);
        Objects.requireNonNull(now, "now must not be null");
        return identities.findPasswordCredential(accountId)
                .map(credential -> !credential.updatedAt().plus(passwordLifecyclePolicy.maxAge()).isAfter(now))
                .orElse(false);
    }

    private IssuedToken issueAccountToken(long accountId, TokenPurpose purpose, Duration ttl) {
        PreparedToken token = prepareToken(ttl);
        accountTokens.create(accountId, purpose, token.tokenHash(), token.expiresAt(), token.issuedAt());
        return token.issued();
    }

    private PreparedToken prepareToken(Duration ttl) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(requirePositive(ttl, "ttl"));
        String rawToken = randomTokens.base64Url(TOKEN_BYTES);
        return new PreparedToken(rawToken, digests.sha256Hex(rawToken), now, expiresAt);
    }

    private Invitation requireUsableInvitation(String rawToken, Instant now) {
        Invitation invitation = invitations.findByTokenHash(tokenHash(rawToken))
                .orElseThrow(() -> new UnauthorizedException(
                        LifecycleErrorCodes.INVITATION_TOKEN_INVALID, "invitation token is not valid"));
        InvitationStatus status = invitation.statusAt(now);
        if (status == InvitationStatus.USED) {
            throw new ConflictException(
                    LifecycleErrorCodes.INVITATION_TOKEN_USED, "invitation token has already been used");
        }
        if (status == InvitationStatus.EXPIRED) {
            throw new UnauthorizedException(
                    LifecycleErrorCodes.INVITATION_TOKEN_EXPIRED, "invitation token has expired");
        }
        return invitation;
    }

    private AccountToken requireUsableToken(String rawToken, TokenPurpose purpose, Instant now) {
        AccountToken token = accountTokens.findByHashAndPurpose(tokenHash(rawToken), purpose)
                .orElseThrow(() -> new UnauthorizedException(LifecycleErrorCodes.TOKEN_INVALID, "token is not valid"));
        TokenStatus status = token.statusAt(now);
        if (status == TokenStatus.USED) {
            throw new ConflictException(LifecycleErrorCodes.TOKEN_USED, "token has already been used");
        }
        if (status == TokenStatus.EXPIRED) {
            throw new UnauthorizedException(LifecycleErrorCodes.TOKEN_EXPIRED, "token has expired");
        }
        return token;
    }

    private void applyNewPassword(long accountId, String newPassword, Instant now) {
        passwordPolicy.validate(newPassword);
        rejectReuse(accountId, newPassword);
        String passwordHash = passwordHasher.hash(newPassword);
        identities.setPasswordCredential(accountId, passwordHash);
        passwordHistory.append(accountId, passwordHash, now);
        passwordHistory.trim(accountId, passwordLifecyclePolicy.historyLength());
    }

    private void rejectReuse(long accountId, String candidate) {
        Optional<PasswordCredential> current = identities.findPasswordCredential(accountId);
        if (current.isPresent() && passwordHasher.matches(candidate, current.get().secretHash())) {
            throw reusedPassword();
        }
        for (PasswordHistoryEntry entry : passwordHistory.recent(accountId, passwordLifecyclePolicy.historyLength())) {
            if (passwordHasher.matches(candidate, entry.passwordHash())) {
                throw reusedPassword();
            }
        }
    }

    private static ValidationException reusedPassword() {
        return new ValidationException(LifecycleErrorCodes.PASSWORD_REUSED, "password was used recently");
    }

    private PasswordCredential requirePasswordCredential(long accountId) {
        return identities.findPasswordCredential(accountId)
                .orElseThrow(() -> new NotFoundException(
                        LifecycleErrorCodes.PASSWORD_CREDENTIAL_NOT_FOUND,
                        "account has no password credential: " + accountId));
    }

    private void requireAccount(long accountId) {
        if (identities.findAccount(accountId).isEmpty()) {
            throw new NotFoundException(IdentityErrorCodes.ACCOUNT_NOT_FOUND, "account not found: " + accountId);
        }
    }

    private String tokenHash(String rawToken) {
        requireNonBlank(rawToken, "rawToken");
        return digests.sha256Hex(rawToken);
    }

    private static void requireMarkedUsed(boolean marked) {
        if (!marked) {
            throw new ConflictException(LifecycleErrorCodes.TOKEN_USED, "token has already been used");
        }
    }

    private static void requireVerificationPurpose(TokenPurpose purpose) {
        if (purpose != TokenPurpose.VERIFY_EMAIL && purpose != TokenPurpose.VERIFY_PHONE) {
            throw new IllegalArgumentException(
                    "purpose must be VERIFY_EMAIL or VERIFY_PHONE but was " + purpose);
        }
    }

    private static String requireEmail(String email) {
        requireNonBlank(email, "email");
        return email.strip();
    }

    private static void requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }

    private static Duration requirePositive(Duration ttl, String field) {
        if (ttl == null || ttl.isZero() || ttl.isNegative() || ttl.toMillis() < 1) {
            throw new IllegalArgumentException(field + " must be positive but was " + ttl);
        }
        return ttl;
    }

    private record PreparedToken(String rawToken, String tokenHash, Instant issuedAt, Instant expiresAt) {

        IssuedToken issued() {
            return new IssuedToken(rawToken, expiresAt);
        }
    }
}