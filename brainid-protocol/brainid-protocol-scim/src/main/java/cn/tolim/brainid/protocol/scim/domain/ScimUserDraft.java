package cn.tolim.brainid.protocol.scim.domain;

public record ScimUserDraft(String userName, String displayName, Boolean active, String externalId) {
}