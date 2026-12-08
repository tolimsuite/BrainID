package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ScimListResponse<T>(
        List<String> schemas,
        int totalResults,
        int startIndex,
        int itemsPerPage,
        @JsonProperty("Resources") List<T> resources) {

    public static final String LIST_SCHEMA = "urn:ietf:params:scim:api:messages:2.0:ListResponse";

    public ScimListResponse {
        if (schemas == null || resources == null) {
            throw new IllegalArgumentException("schemas and resources must not be null");
        }
        schemas = List.copyOf(schemas);
        resources = List.copyOf(resources);
    }

    public static <T> ScimListResponse<T> of(List<T> resources, long totalResults, int startIndex) {
        return new ScimListResponse<>(
                List.of(LIST_SCHEMA), Math.toIntExact(totalResults), startIndex, resources.size(), resources);
    }
}