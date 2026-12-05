package cn.tolim.brainid.platform.sdk.core.model;

public record UpdateUserRequest(
        String displayName,
        String email,
        String mobile,
        String orgId,
        Boolean active) {
}