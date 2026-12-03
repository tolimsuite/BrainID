package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationGrantSource(SourceType type, String id, String code, String name) {

    public AuthorizationGrantSource {
        if (type == null) {
            throw new IllegalArgumentException("type is required");
        }
        if (id == null) {
            throw new IllegalArgumentException("id is required");
        }
        if (code == null) {
            throw new IllegalArgumentException("code is required");
        }
    }
}
