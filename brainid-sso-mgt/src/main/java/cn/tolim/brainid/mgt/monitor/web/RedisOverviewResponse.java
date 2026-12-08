package cn.tolim.brainid.mgt.monitor.web;

import java.util.List;

public record RedisOverviewResponse(
        long uptimeSeconds,
        long keys,
        long hits,
        long misses,
        double hitRate,
        long usedMemory,
        long peakMemory,
        double datasetPercent,
        double fragmentationRatio,
        long rssMemory,
        long systemTotalMemory,
        long maxMemory,
        int connectedClients,
        int maxClients,
        long totalConnections,
        long totalCommands,
        List<RedisCommandCount> commands,
        List<RedisTrendPoint> trend,
        String version,
        String role,
        String mode,
        long expiredKeys,
        String maxMemoryPolicy,
        String rdbLastSaveStatus,
        boolean aofEnabled,
        String aofLastWriteStatus) {
}