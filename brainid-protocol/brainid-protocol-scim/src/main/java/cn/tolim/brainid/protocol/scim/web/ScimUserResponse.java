package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ScimUserResponse(
        List<String> schemas,
        String id,
        String externalId,
        String userName,
        String displayName,
        boolean active,
        ScimMeta meta) {
}