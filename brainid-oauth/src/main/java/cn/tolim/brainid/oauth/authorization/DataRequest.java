package cn.tolim.brainid.oauth.authorization;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = false)
public record DataRequest(
        @NotBlank
        @Pattern(regexp = "^[a-z][a-z0-9_]{1,63}$")
        String dataset,
        @NotBlank
        String action,
        @Size(max = 32)
        List<@Valid ResourceAttribute> attributes) {

    public cn.tolim.brainid.communal.data.authz.decision.DataRequest toDomain() {
        return new cn.tolim.brainid.communal.data.authz.decision.DataRequest(
                dataset,
                action,
                attributes == null
                        ? List.of()
                        : attributes.stream().map(ResourceAttribute::toDomain).toList());
    }
}
