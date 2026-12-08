package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ScimResourceType(
        List<String> schemas,
        String id,
        String name,
        String endpoint,
        String description,
        String schema,
        List<SchemaExtension> schemaExtensions,
        ScimMeta meta) {

    public record SchemaExtension(String schema, boolean required) {
    }
}