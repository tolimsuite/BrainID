package cn.tolim.brainid.mgt.monitor.web;

import java.time.Instant;

public record HostJvmMetrics(
        long heapUsed,
        long heapMax,
        long heapCommitted,
        long nonHeapUsed,
        long metaspaceUsed,
        int loadedClasses,
        int threads,
        int daemonThreads,
        long gcCount,
        long gcTimeMillis,
        String javaVersion,
        String vmName,
        Instant startedAt) {
}