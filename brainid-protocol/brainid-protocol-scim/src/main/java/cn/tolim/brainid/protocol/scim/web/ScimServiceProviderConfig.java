package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ScimServiceProviderConfig(
        List<String> schemas,
        String documentationUri,
        Patch patch,
        Bulk bulk,
        Filter filter,
        ChangePassword changePassword,
        Sort sort,
        Etag etag,
        List<AuthenticationScheme> authenticationSchemes) {

    public record Patch(boolean supported) {
    }

    public record Bulk(boolean supported, int maxOperations, int maxPayloadSize) {
    }

    public record Filter(boolean supported, int maxResults) {
    }

    public record ChangePassword(boolean supported) {
    }

    public record Sort(boolean supported) {
    }

    public record Etag(boolean supported) {
    }

    public record AuthenticationScheme(
            String type, String name, String description, String specUri, boolean primary) {
    }
}