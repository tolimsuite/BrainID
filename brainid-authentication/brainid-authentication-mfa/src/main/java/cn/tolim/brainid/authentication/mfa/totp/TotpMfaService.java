package cn.tolim.brainid.authentication.mfa.totp;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.totp.Totp;
import cn.tolim.brainid.communal.crypto.totp.TotpEnrollment;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredential;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialRepository;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialSummary;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialType;
import cn.tolim.brainid.authentication.mfa.credential.NewMfaCredential;
import cn.tolim.brainid.authentication.mfa.error.MfaErrorCodes;

public final class TotpMfaService {

    private final MfaCredentialRepository credentials;
    private final Totp totp;
    private final Clock clock;
    private final TotpSettings settings;

    public TotpMfaService(
            MfaCredentialRepository credentials, Totp totp, Clock clock, TotpSettings settings) {
        this.credentials = credentials;
        this.totp = totp;
        this.clock = clock;
        this.settings = settings;
    }

    public TotpEnrollmentView enroll(long accountId, String accountName, String credentialName) {
        requireAccountId(accountId);
        String user = requireAccountName(accountName);
        String name = requireCredentialName(credentialName);
        if (credentials.existsEnabledByName(accountId, MfaCredentialType.TOTP, name)) {
            throw new ConflictException(
                    MfaErrorCodes.MFA_CREDENTIAL_NAME_TAKEN, "mfa credential name is already taken");
        }
        if (credentials.countEnabled(accountId, MfaCredentialType.TOTP) >= settings.enrollmentLimit()) {
            throw new ConflictException(
                    MfaErrorCodes.MFA_ENROLLMENT_LIMIT_REACHED,
                    "totp enrollment limit of " + settings.enrollmentLimit() + " is reached");
        }
        TotpEnrollment enrollment = totp.createEnrollment();
        MfaCredential credential;
        try {
            credential = credentials.create(new NewMfaCredential(
                    accountId, MfaCredentialType.TOTP, name, enrollment.keyId(), null, null, 0));
        } catch (RuntimeException e) {
            // the managed key already exists, so a failed insert must not leave it behind
            destroyEnrollmentKey(enrollment.keyId(), e);
            throw e;
        }
        return new TotpEnrollmentView(
                credential.id(),
                credential.name(),
                enrollment.secretBase32(),
                TotpProvisioningUri.create(settings.issuer(), user, enrollment),
                enrollment.algorithm(),
                enrollment.digits(),
                enrollment.periodSeconds());
    }

    public boolean verify(long accountId, String code) {
        requireAccountId(accountId);
        if (code == null || code.isBlank()) {
            return false;
        }
        String normalized = code.strip();
        Instant now = clock.instant();
        for (MfaCredential credential : credentials.findEnabled(accountId, MfaCredentialType.TOTP)) {
            if (totp.verify(credential.secretKeyId(), normalized, now, settings.window())) {
                return credentials.markUsed(accountId, credential.id(), now);
            }
        }
        return false;
    }

    public void disable(long accountId, long credentialId) {
        requireAccountId(accountId);
        MfaCredential credential = credentials.findById(accountId, credentialId)
                .orElseThrow(() -> new NotFoundException(
                        MfaErrorCodes.MFA_CREDENTIAL_NOT_FOUND, "mfa credential not found: " + credentialId));
        if (credential.type() != MfaCredentialType.TOTP) {
            throw new ValidationException(
                    MfaErrorCodes.MFA_CREDENTIAL_FACTOR_MISMATCH, "credential is not a totp credential");
        }
        credentials.disable(accountId, credentialId, clock.instant());
        totp.destroyKey(credential.secretKeyId());
    }

    public List<MfaCredentialSummary> list(long accountId) {
        requireAccountId(accountId);
        return credentials.findByAccountId(accountId).stream()
                .filter(credential -> credential.type() == MfaCredentialType.TOTP)
                .map(MfaCredentialSummary::of)
                .toList();
    }

    private void destroyEnrollmentKey(String keyId, RuntimeException failure) {
        try {
            totp.destroyKey(keyId);
        } catch (RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    private static void requireAccountId(long accountId) {
        if (accountId <= 0) {
            throw new IllegalArgumentException("accountId must be positive but was " + accountId);
        }
    }

    private static String requireAccountName(String accountName) {
        if (accountName == null || accountName.isBlank()) {
            throw new IllegalArgumentException("accountName must not be blank");
        }
        return accountName.strip();
    }

    private static String requireCredentialName(String credentialName) {
        if (credentialName == null || credentialName.isBlank()) {
            throw new ValidationException(
                    MfaErrorCodes.MFA_CREDENTIAL_NAME_INVALID, "credential name must not be blank");
        }
        return credentialName.strip();
    }
}