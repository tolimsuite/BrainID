package cn.tolim.brainid.communal.data.authorization;

import java.time.Instant;

public record OrgDomain(
        String id,
        String instId,
        String orgId,
        String domain,
        boolean verified,
        String createdBy,
        Instant createdDate) {
}