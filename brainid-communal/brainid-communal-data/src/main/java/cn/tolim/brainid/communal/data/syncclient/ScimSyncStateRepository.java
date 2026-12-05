package cn.tolim.brainid.communal.data.syncclient;

import java.time.Instant;

public interface ScimSyncStateRepository {

    ScimSyncState find(String instId, String connectionId, ScimResourceType resource);

    void save(String instId, String connectionId, ScimResourceType resource,
              String lastValue, Instant updatedAt);
}