package cn.tolim.brainid.communal.data.authorization;

import java.time.Instant;

public record ProjectGrant(
        String id,
        String instId,
        String appId,
        String orgId,
        String roleId,
        String createdBy,
        Instant createdDate) {
}