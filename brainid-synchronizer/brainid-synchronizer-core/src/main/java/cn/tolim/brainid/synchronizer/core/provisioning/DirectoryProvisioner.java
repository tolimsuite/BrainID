package cn.tolim.brainid.synchronizer.core.provisioning;

import java.util.Optional;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;

public interface DirectoryProvisioner {

    Optional<Long> findAccount(ExternalIdentity identity);

    // Only called from management-initiated synchronization, never while resolving a login.
    void provision(ExternalIdentityProfile profile);
}