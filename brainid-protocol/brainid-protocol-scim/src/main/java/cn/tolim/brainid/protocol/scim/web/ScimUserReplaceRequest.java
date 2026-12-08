package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ScimUserReplaceRequest(
        List<String> schemas,
        @NotBlank String userName,
        String displayName,
        Boolean active,
        String externalId) {
}