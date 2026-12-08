package cn.tolim.brainid.mgt.monitor.web;

public record HostDiskMetrics(long total, long usable, double usedPercent) {
}