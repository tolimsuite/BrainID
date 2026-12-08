package cn.tolim.brainid.synchronizer.core.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import cn.tolim.brainid.synchronizer.core.provisioning.DirectoryProvisioner;

final class RecordingDirectoryProvisioner implements DirectoryProvisioner {

    private final Set<ExternalIdentity> existingIdentities;
    private final List<ExternalIdentityProfile> provisionedProfiles = new ArrayList<>();

    RecordingDirectoryProvisioner(Set<ExternalIdentity> existingIdentities) {
        this.existingIdentities = Set.copyOf(existingIdentities);
    }

    @Override
    public Optional<Long> findAccount(ExternalIdentity identity) {
        return existingIdentities.contains(identity) ? Optional.of(1L) : Optional.empty();
    }

    @Override
    public void provision(ExternalIdentityProfile profile) {
        provisionedProfiles.add(profile);
    }

    List<ExternalIdentityProfile> provisionedProfiles() {
        return provisionedProfiles;
    }
}