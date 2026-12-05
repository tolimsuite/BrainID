package cn.tolim.brainid.communal.data.syncclient;

import java.time.Instant;

public interface SyncRunReportRepository {

    long countUsers(String instId);

    long countGroups(String instId);

    long countProcessedObjects(String instId, String syncId, Instant since);

    void recordMigrationSummary(String instId, String syncId, String syncName,
                                int created, int updated, int skipped, int failed,
                                Instant recordedAt);
}