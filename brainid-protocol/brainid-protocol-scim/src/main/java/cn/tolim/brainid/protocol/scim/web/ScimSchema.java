package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ScimSchema(
        List<String> schemas,
        String id,
        String name,
        String description,
        List<ScimSchemaAttribute> attributes,
        ScimMeta meta) {
}