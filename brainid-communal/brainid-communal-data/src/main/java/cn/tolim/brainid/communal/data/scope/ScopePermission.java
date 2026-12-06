package cn.tolim.brainid.communal.data.scope;

import java.time.Instant;

public record ScopePermission(
        String id,
        String instId,
        String appId,
        String scope,
        String resourceId,
        String permissionCode,
        String createdBy,
        Instant createdDate) {
}