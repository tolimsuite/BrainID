package cn.tolim.brainid.openapi.identity;

import java.util.Date;

public record OrganizationView(
        String id,
        String code,
        String name,
        String parentId,
        String codePath,
        String namePath,
        int level,
        boolean active,
        int status,
        Date createdDate) {
}