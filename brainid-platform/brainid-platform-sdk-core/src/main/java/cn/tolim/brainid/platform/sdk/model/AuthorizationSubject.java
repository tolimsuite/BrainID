package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationSubject(
        String userId,
        String username,
        String displayName,
        String departmentId,
        String instId) {

    public AuthorizationSubject {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
        if (username == null) {
            throw new IllegalArgumentException("username is required");
        }
        if (instId == null) {
            throw new IllegalArgumentException("instId is required");
        }
    }
}
