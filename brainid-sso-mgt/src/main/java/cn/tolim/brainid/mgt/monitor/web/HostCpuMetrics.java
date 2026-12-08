package cn.tolim.brainid.mgt.monitor.web;

public record HostCpuMetrics(
        double totalPercent,
        double userPercent,
        double systemPercent,
        double waitPercent,
        double processPercent) {
}