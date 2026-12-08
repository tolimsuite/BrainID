package cn.tolim.brainid.mgt.monitor.web;

import java.util.List;

public record HostOverviewResponse(
        long processUptimeSeconds,
        long systemProcesses,
        long availableMemory,
        long availableDisk,
        long diskReadBytesPerSecond,
        long diskWriteBytesPerSecond,
        long networkInBytesPerSecond,
        long networkOutBytesPerSecond,
        HostCpuMetrics cpu,
        HostMemoryMetrics memory,
        HostDiskMetrics disk,
        HostJvmMetrics jvm,
        HostHardwareInfo host,
        List<HostTrendPoint> trend) {
}