package cn.tolim.brainid.protocol.scim.web;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ScimMeta(
        Instant created,
        Instant lastModified,
        String location,
        String resourceType,
        String version) {
}