package cn.tolim.brainid.communal.data.authz.access;

public record ApplicationAccessResult(
        boolean allowed,
        String appId,
        String appName) {

    public ApplicationAccessResult {
        if (appId == null || appId.isBlank()) {
            throw new IllegalArgumentException("appId must not be null or blank");
        }
        if (appName == null) {
            throw new IllegalArgumentException("appName must not be null");
        }
    }
}