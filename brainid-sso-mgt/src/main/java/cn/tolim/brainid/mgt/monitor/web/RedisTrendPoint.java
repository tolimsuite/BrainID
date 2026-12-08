package cn.tolim.brainid.mgt.monitor.web;

import java.time.Instant;

public record RedisTrendPoint(
        Instant time,
        double qps,
        long lookups,
        double netInBytesPerSecond,
        double netOutBytesPerSecond) {
}