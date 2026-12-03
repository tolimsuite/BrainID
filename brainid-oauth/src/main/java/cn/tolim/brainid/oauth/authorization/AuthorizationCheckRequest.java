package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import cn.tolim.brainid.communal.data.authz.decision.DecisionRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.List;

@JsonDeserialize(using = AuthorizationCheckRequestDeserializer.class)
public record AuthorizationCheckRequest(
        @NotNull
        DecisionMode mode,
        boolean includeProvenance,
        @NotEmpty
        @Size(max = 50)
        List<@Valid AuthorizationItem> requests) {

    public DecisionRequest toDomain() {
        return new DecisionRequest(
                requests.stream().map(AuthorizationItem::toDomain).toList(),
                mode,
                includeProvenance);
    }
}
