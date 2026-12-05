package cn.tolim.brainid.communal.data.syncclient;

import java.time.Instant;
import java.util.List;

public interface ScimConnectionRepository {

    List<ScimConnection> page(String instId, int offset, int limit);

    List<ScimConnection> findEnabled(String instId);

    long count(String instId);

    ScimConnection find(String instId, String id);

    ScimConnection insert(ScimConnection connection);

    ScimConnection update(ScimConnection connection);

    boolean delete(String instId, String id);

    void markRun(String instId, String id, String status, Instant lastRun);
}