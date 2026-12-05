package cn.tolim.brainid.communal.data.syncclient;

import java.time.Instant;

public record ScimSyncState(
        String id,
        String instId,
        String connectionId,
        ScimResourceType resource,
        String lastValue,
        Instant updateDate) {
}