package cn.tolim.brainid.communal.data.authz.decision;

import java.util.List;

public record AuthorizationSnapshot(
        String appId,
        String appName,
        AccessMode accessMode,
        List<String> permissions,
        List<GrantSource> roles,
        List<GrantSource> groups,
        List<DatasetGrant> datasets,
        DecisionVersion version,
        boolean truncated) {

    public AuthorizationSnapshot {
        if (appId == null) {
            throw new IllegalArgumentException("appId must not be null");
        }
        if (appName == null) {
            throw new IllegalArgumentException("appName must not be null");
        }
        if (accessMode == null) {
            throw new IllegalArgumentException("accessMode must not be null");
        }
        if (permissions == null) {
            throw new IllegalArgumentException("permissions must not be null");
        }
        if (roles == null) {
            throw new IllegalArgumentException("roles must not be null");
        }
        if (groups == null) {
            throw new IllegalArgumentException("groups must not be null");
        }
        if (datasets == null) {
            throw new IllegalArgumentException("datasets must not be null");
        }
        if (version == null) {
            throw new IllegalArgumentException("version must not be null");
        }
        permissions = List.copyOf(permissions);
        roles = List.copyOf(roles);
        groups = List.copyOf(groups);
        datasets = List.copyOf(datasets);
    }
}
