package cn.tolim.brainid.mgt.monitor.web;

import java.time.Instant;

public record HostTrendPoint(
        Instant time,
        double cpuPercent,
        double memoryPercent,
        double networkInBytesPerSecond,
        double networkOutBytesPerSecond) {
}