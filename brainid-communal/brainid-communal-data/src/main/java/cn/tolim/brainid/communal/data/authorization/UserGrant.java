package cn.tolim.brainid.communal.data.authorization;

import java.time.Instant;

public record UserGrant(
        String id,
        String instId,
        String userId,
        String appId,
        String orgId,
        String roleId,
        String createdBy,
        Instant createdDate) {
}