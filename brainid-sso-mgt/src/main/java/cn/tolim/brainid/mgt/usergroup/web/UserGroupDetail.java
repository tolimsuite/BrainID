package cn.tolim.brainid.mgt.usergroup.web;

import java.time.Instant;
import java.util.List;

public record UserGroupDetail(
        long id,
        String name,
        String code,
        String status,
        long memberCount,
        int sortOrder,
        Instant createdAt,
        Instant updatedAt,
        List<UserGroupMemberView> members) {
}