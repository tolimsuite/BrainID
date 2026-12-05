package cn.tolim.brainid.openapi.identity;

import java.util.Date;

public record GroupMemberView(
        String id,
        String memberId,
        String username,
        String displayName,
        String type,
        Date createdDate) {
}