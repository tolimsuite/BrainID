package cn.tolim.brainid.openapi.identity;

import java.util.Date;

public record RoleView(
        String id,
        String code,
        String name,
        String category,
        String appId,
        boolean active,
        int status,
        String description,
        Date createdDate) {
}