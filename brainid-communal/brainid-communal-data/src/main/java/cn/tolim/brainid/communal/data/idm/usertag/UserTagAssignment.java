package cn.tolim.brainid.communal.data.idm.usertag;

import java.time.Instant;

public record UserTagAssignment(
        String id,
        String instId,
        String userId,
        String tagId,
        String createdBy,
        Instant createdDate) {
}