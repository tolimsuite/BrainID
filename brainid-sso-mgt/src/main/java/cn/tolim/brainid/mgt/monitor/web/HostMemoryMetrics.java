package cn.tolim.brainid.mgt.monitor.web;

public record HostMemoryMetrics(long total, long available, double usedPercent) {
}