package cn.tolim.brainid.authentication.mfa.credential;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MfaCredentialRepository {

    MfaCredential create(NewMfaCredential credential);

    List<MfaCredential> findByAccountId(long accountId);

    List<MfaCredential> findEnabled(long accountId, MfaCredentialType type);

    Optional<MfaCredential> findById(long accountId, long credentialId);

    Optional<MfaCredential> findByCredentialId(String credentialId);

    long countEnabled(long accountId, MfaCredentialType type);

    boolean existsEnabledByName(long accountId, MfaCredentialType type, String name);

    boolean markUsed(long accountId, long credentialId, Instant usedAt);

    boolean disable(long accountId, long credentialId, Instant updatedAt);

    boolean advanceSignatureCounter(
            long accountId, long credentialId, long expectedSignCount, long newSignCount, Instant usedAt);
}