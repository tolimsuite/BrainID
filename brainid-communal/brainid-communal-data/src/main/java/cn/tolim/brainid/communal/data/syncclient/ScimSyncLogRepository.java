package cn.tolim.brainid.communal.data.syncclient;

import java.util.List;

public interface ScimSyncLogRepository {

    void insert(ScimSyncLog log);

    List<ScimSyncLog> page(String instId, String connectionId, int offset, int limit);

    long count(String instId, String connectionId);
}