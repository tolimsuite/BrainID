package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ScimGroupReplaceRequest(
        List<String> schemas,
        @NotBlank String displayName,
        @Valid List<ScimMemberRequest> members) {
}