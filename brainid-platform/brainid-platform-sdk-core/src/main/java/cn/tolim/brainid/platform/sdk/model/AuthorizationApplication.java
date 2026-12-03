package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationApplication(String appId, String appName, AccessMode accessMode) {

    public AuthorizationApplication {
        if (appId == null) {
            throw new IllegalArgumentException("appId is required");
        }
        if (appName == null) {
            throw new IllegalArgumentException("appName is required");
        }
        if (accessMode == null) {
            throw new IllegalArgumentException("accessMode is required");
        }
    }
}
