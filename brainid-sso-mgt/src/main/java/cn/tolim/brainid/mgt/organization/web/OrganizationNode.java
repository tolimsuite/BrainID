package cn.tolim.brainid.mgt.organization.web;

import java.time.Instant;
import java.util.List;

public record OrganizationNode(
        long id,
        Long parentId,
        String name,
        String code,
        String status,
        String effectiveStatus,
        long memberCount,
        int sortOrder,
        Instant createdAt,
        Instant updatedAt,
        List<OrganizationNode> children) {
}