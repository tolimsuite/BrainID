package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ScimError(
        List<String> schemas,
        String scimType,
        String detail,
        @JsonProperty("status") String status) {

    public static final String ERROR_SCHEMA = "urn:ietf:params:scim:api:messages:2.0:Error";

    public ScimError {
        if (schemas == null) {
            throw new IllegalArgumentException("schemas must not be null");
        }
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        schemas = List.copyOf(schemas);
    }

    public static ScimError of(int status, String scimType, String detail) {
        return new ScimError(List.of(ERROR_SCHEMA), scimType, detail, Integer.toString(status));
    }
}