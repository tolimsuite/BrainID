package cn.tolim.brainid.communal.data.syncclient;

import java.time.Instant;

public record ScimSyncLog(
        String id,
        String instId,
        String connectionId,
        ScimResourceType resource,
        String status,
        int created,
        int updated,
        int skipped,
        int failed,
        String message,
        Instant createdDate) {
}