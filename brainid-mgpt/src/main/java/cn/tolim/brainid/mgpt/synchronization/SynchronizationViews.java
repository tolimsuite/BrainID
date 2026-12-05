package cn.tolim.brainid.mgpt.synchronization;

import java.time.Instant;
import java.util.Date;
import java.util.List;

public final class SynchronizationViews {

    private SynchronizationViews() {
    }

    public record Connector(
            String id,
            String connName,
            int justInTime,
            String scheduler,
            String providerUrl,
            String principal,
            String credentials,
            String filters,
            String description,
            String createdBy,
            String modifiedBy,
            Date createdDate,
            Date modifiedDate,
            String status,
            String instId,
            String instName) {
    }

    public record Synchronizer(
            String id,
            Integer syncStartTime,
            String name,
            String sourceType,
            String resumeTime,
            String suspendTime,
            String scheduler,
            String providerUrl,
            String driverClass,
            String principal,
            String credentials,
            String userBasedn,
            String userFilters,
            String orgBasedn,
            String orgFilters,
            String msadDomain,
            String sslSwitch,
            String trustStore,
            String trustStorePassword,
            String description,
            String createdBy,
            String modifiedBy,
            Date createdDate,
            Date modifiedDate,
            String status,
            String service,
            String instId,
            String instName,
            String incrementalColumn) {
    }

    public record SyncMapping(
            Long id,
            Long syncId,
            String name,
            String objectType,
            String targetField,
            String targetFieldName,
            String sourceField,
            String sourceFieldName,
            String description,
            Long createUser,
            Date createTime,
            Long updateUser,
            Date updateTime,
            String instId) {
    }

    public record SyncCheckpointView(
            String id,
            String resource,
            String lastValue,
            Instant updateDate) {
    }

    public record SyncCheckpointList(
            String synchronizerId,
            List<SyncCheckpointView> checkpoints) {
    }

    public record MigrationReport(
            int created,
            int updated,
            int skipped,
            int failed) {
    }

    public record SynchronizerRun(
            String synchronizerId,
            String mode,
            String usersCheckpoint,
            MigrationReport report) {
    }

    public record SyncRunResponse(
            List<SynchronizerRun> runs) {
    }
}