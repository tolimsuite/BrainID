package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ScimGroupResponse(
        List<String> schemas,
        String id,
        String displayName,
        List<ScimMemberResponse> members,
        ScimMeta meta) {
}