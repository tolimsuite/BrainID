package cn.tolim.brainid.protocol.scim.web;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import cn.tolim.brainid.protocol.scim.patch.ScimPatchInput;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ScimPatchRequest(
        List<String> schemas,
        @NotEmpty @Valid
        @JsonProperty("Operations") @JsonAlias("operations") List<ScimPatchInput> operations) {
}