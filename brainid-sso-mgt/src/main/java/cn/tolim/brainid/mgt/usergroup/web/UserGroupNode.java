package cn.tolim.brainid.mgt.usergroup.web;

import java.time.Instant;

public record UserGroupNode(
        long id,
        String name,
        String code,
        String status,
        long memberCount,
        int sortOrder,
        Instant createdAt,
        Instant updatedAt) {
}