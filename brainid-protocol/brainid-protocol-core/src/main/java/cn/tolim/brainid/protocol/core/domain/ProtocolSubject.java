package cn.tolim.brainid.protocol.core.domain;

import java.util.Objects;

public record ProtocolSubject(long accountId, String tenantId, String username, String displayName) {

    public ProtocolSubject {
        if (accountId <= 0) {
            throw new IllegalArgumentException("accountId must be positive but was " + accountId);
        }
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        Objects.requireNonNull(username, "username must not be null");
        Objects.requireNonNull(displayName, "displayName must not be null");
    }

    public String subjectId() {
        return Long.toString(accountId);
    }
}