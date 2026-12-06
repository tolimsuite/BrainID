package cn.tolim.brainid.communal.data.migration;

import java.time.Instant;
import java.util.List;

public interface MigrationJobRepository {

    List<MigrationJob> page(String instId, int offset, int limit);

    long count(String instId);

    MigrationJob find(String instId, String id);

    void insert(MigrationJob job);

    boolean markRunning(String instId, String id, Instant startedDate);

    boolean restart(String instId, String id, Instant startedDate);

    boolean finish(String instId, String id, MigrationJobStatus status, String summary,
                   Instant completedDate);

    boolean cancel(String instId, String id, String summary, Instant completedDate);

    boolean delete(String instId, String id);
}