package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.DecisionItem;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = false)
public record AuthorizationItem(
        @NotBlank
        @Size(max = 200)
        @Pattern(regexp = "^[a-z][a-z0-9_.:-]{1,199}$")
        String code,
        @Valid
        DataRequest data) {

    public DecisionItem toDomain() {
        return new DecisionItem(code, data == null ? null : data.toDomain());
    }
}
