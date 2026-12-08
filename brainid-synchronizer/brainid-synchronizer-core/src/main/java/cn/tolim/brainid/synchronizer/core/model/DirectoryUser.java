package cn.tolim.brainid.synchronizer.core.model;

import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;

public record DirectoryUser(ExternalIdentityProfile profile, boolean active) {

    public DirectoryUser {
        if (profile == null) {
            throw new IllegalArgumentException("profile must not be null");
        }
    }
}