package cn.tolim.brainid.platform.sdk.core.model;

public record UpdateOrganizationRequest(
        String name,
        String code,
        String parentId) {
}