package cn.tolim.brainid.openapi.identity;

import java.util.Date;

public record UserView(
        String id,
        String username,
        String displayName,
        String email,
        String mobile,
        String orgId,
        boolean active,
        int status,
        Date createdDate) {
}