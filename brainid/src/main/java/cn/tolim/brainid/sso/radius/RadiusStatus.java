package cn.tolim.brainid.sso.radius;

public record RadiusStatus(
        boolean enabled,
        int port,
        long requestCount,
        long acceptCount,
        long rejectCount,
        long malformedCount) {
}