package cn.tolim.brainid.communal.data.idm.usertag;

import java.time.Instant;

public record UserTag(
        String id,
        String instId,
        String name,
        String color,
        int status,
        String createdBy,
        Instant createdDate) {
}