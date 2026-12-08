package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ScimSchemaAttribute(
        String name,
        String type,
        boolean multiValued,
        String description,
        boolean required,
        boolean caseExact,
        String mutability,
        String returned,
        String uniqueness,
        List<ScimSchemaAttribute> subAttributes) {
}