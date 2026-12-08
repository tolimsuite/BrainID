package cn.tolim.brainid.protocol.scim.domain;

import java.time.Instant;
import java.util.List;

public record ScimGroup(
        long orgUnitId,
        String displayName,
        List<ScimGroupMember> members,
        int version,
        Instant createdAt,
        Instant updatedAt) {

    public ScimGroup {
        if (members == null) {
            throw new IllegalArgumentException("members must not be null");
        }
        members = List.copyOf(members);
    }
}