package cn.tolim.brainid.platform.sdk.core.model;

public record CreateUserRequest(
        String username,
        String password,
        String displayName,
        String email,
        String mobile,
        String orgId,
        Boolean active) {

    public CreateUserRequest {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username is required");
        }
    }
}