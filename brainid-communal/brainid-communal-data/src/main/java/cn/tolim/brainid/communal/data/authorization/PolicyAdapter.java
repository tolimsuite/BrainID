package cn.tolim.brainid.communal.data.authorization;

import java.time.Instant;

public record PolicyAdapter(
        String id,
        String instId,
        String name,
        String type,
        String tableName,
        int status,
        String createdBy,
        Instant createdDate) {
}