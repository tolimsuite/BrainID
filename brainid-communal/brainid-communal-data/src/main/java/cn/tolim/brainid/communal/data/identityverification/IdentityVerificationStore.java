package cn.tolim.brainid.communal.data.identityverification;

import java.util.Optional;

public interface IdentityVerificationStore {

    void insert(IdentityVerification verification);

    Optional<IdentityVerification> findById(String id, String instId, String userId);

    Optional<IdentityVerification> findByReference(String reference, String instId, String userId);

    Optional<IdentityVerification> findLatest(String instId, String userId, IdentityVerificationType type);

    boolean updateStatus(IdentityVerification verification);
}