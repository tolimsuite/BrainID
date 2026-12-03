package cn.tolim.brainid.communal.data.authz.decision;

public record AuthorizationApplication(
        String appId,
        String appName,
        String instId,
        AccessMode accessMode,
        DataDefault dataDefault,
        int status) {

    public AuthorizationApplication {
        if (appId == null) {
            throw new IllegalArgumentException("appId must not be null");
        }
        if (appName == null) {
            throw new IllegalArgumentException("appName must not be null");
        }
        if (instId == null) {
            throw new IllegalArgumentException("instId must not be null");
        }
        if (accessMode == null) {
            throw new IllegalArgumentException("accessMode must not be null");
        }
        if (dataDefault == null) {
            throw new IllegalArgumentException("dataDefault must not be null");
        }
    }
}
