package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;

@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ScimUserCreateRequest(
        List<String> schemas,
        @NotBlank String userName,
        String displayName,
        Boolean active,
        String externalId) {
}