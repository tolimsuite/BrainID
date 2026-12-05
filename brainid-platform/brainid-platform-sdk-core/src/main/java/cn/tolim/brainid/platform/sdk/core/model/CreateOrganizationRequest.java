package cn.tolim.brainid.platform.sdk.core.model;

public record CreateOrganizationRequest(
        String name,
        String code,
        String parentId) {

    public CreateOrganizationRequest {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
    }
}