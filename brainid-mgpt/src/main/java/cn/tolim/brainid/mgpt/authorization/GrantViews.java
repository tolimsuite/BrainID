package cn.tolim.brainid.mgpt.authorization;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

public final class GrantViews {

    private GrantViews() {
    }

    public record UserGrantView(
            String id,
            String userId,
            String appId,
            String orgId,
            String roleId,
            String createdBy,
            Instant createdDate) {
    }

    public record UserGrantCreateRequest(
            @NotBlank String userId,
            @NotBlank String appId,
            @NotBlank String roleId,
            String orgId) {
    }

    public record ProjectGrantView(
            String id,
            String appId,
            String orgId,
            String roleId,
            String createdBy,
            Instant createdDate) {
    }

    public record ProjectGrantCreateRequest(
            @NotBlank String appId,
            @NotBlank String orgId,
            @NotBlank String roleId) {
    }
}