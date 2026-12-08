package cn.tolim.brainid.mgt.monitor.web;

public record HostHardwareInfo(
        String hostname,
        String os,
        String kernel,
        String arch,
        String cpuModel,
        int physicalCores,
        int logicalCores,
        long physicalMemory,
        long usedMemory,
        long swapTotal,
        long swapUsed,
        long diskTotal,
        long diskUsed,
        int databaseActive,
        int databaseIdle,
        int databaseMax,
        Long redisMemory,
        Double redisHitRate) {
}