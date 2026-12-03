package cn.tolim.brainid.oauth.authorization;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@JsonIgnoreProperties(ignoreUnknown = false)
public record AttributeValue(
        @NotBlank
        @Pattern(regexp = "STRING|NUMBER|BOOLEAN|STRING_LIST")
        String type,
        @NotNull
        String value) {

    public cn.tolim.brainid.communal.data.authz.decision.AttributeValue toDomain() {
        return new cn.tolim.brainid.communal.data.authz.decision.AttributeValue(type, value);
    }

    public static AttributeValue from(
            cn.tolim.brainid.communal.data.authz.decision.AttributeValue value) {
        return new AttributeValue(value.type(), value.value());
    }
}
