package cn.tolim.brainid.oauth.authorization;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@JsonIgnoreProperties(ignoreUnknown = false)
public record ResourceAttribute(
        @NotBlank
        @Pattern(regexp = "^resource\\.[a-z][a-zA-Z0-9_]{0,63}$")
        String name,
        @NotNull
        @Valid
        AttributeValue value) {

    public cn.tolim.brainid.communal.data.authz.decision.ResourceAttribute toDomain() {
        return new cn.tolim.brainid.communal.data.authz.decision.ResourceAttribute(
                name.substring("resource.".length()), value.toDomain());
    }
}
