package cn.tolim.brainid.radius;

public record RadiusStatus(
        boolean enabled,
        int port,
        long requestCount,
        long acceptCount,
        long rejectCount,
        long malformedCount) {
}