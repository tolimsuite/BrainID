package cn.tolim.brainid.communal.data.migration;

import java.time.Instant;

public record MigrationJob(
        String id,
        String instId,
        String name,
        MigrationSourceType sourceType,
        String config,
        String mapping,
        MigrationJobStatus status,
        String summary,
        String createdBy,
        Instant createdDate,
        Instant startedDate,
        Instant completedDate) {
}