package cn.tolim.brainid.core.identity.account;

import java.util.Objects;

public record LocalAccountRef(long id, String loginName, String displayName, boolean enabled) {

    public LocalAccountRef {
        if (id < 1) {
            throw new IllegalArgumentException("id must be positive but was " + id);
        }
        Objects.requireNonNull(loginName, "loginName must not be null");
    }
}