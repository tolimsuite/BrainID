package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationSnapshotResponse(
        String appId,
        String appName,
        AccessMode accessMode,
        List<String> permissions,
        List<AuthorizationGrantSource> roles,
        List<AuthorizationGrantSource> groups,
        List<AuthorizationDataset> datasets,
        AuthorizationVersion version,
        boolean truncated) {

    public AuthorizationSnapshotResponse {
        if (appId == null) {
            throw new IllegalArgumentException("appId is required");
        }
        if (appName == null) {
            throw new IllegalArgumentException("appName is required");
        }
        if (accessMode == null) {
            throw new IllegalArgumentException("accessMode is required");
        }
        if (permissions == null) {
            throw new IllegalArgumentException("permissions are required");
        }
        if (roles == null) {
            throw new IllegalArgumentException("roles are required");
        }
        if (groups == null) {
            throw new IllegalArgumentException("groups are required");
        }
        if (datasets == null) {
            throw new IllegalArgumentException("datasets are required");
        }
        if (version == null) {
            throw new IllegalArgumentException("version is required");
        }
        permissions = List.copyOf(permissions);
        roles = List.copyOf(roles);
        groups = List.copyOf(groups);
        datasets = List.copyOf(datasets);
    }
}
