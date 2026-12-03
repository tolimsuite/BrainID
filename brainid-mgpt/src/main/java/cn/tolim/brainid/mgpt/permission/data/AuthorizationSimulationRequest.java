package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSubject;
import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.authz.decision.DecisionItem;
import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import cn.tolim.brainid.communal.data.authz.decision.DecisionRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AuthorizationSimulationRequest(
        @NotBlank
        String userId,
        @NotBlank
        String appId,
        @NotEmpty
        @Size(max = 50)
        List<@Valid Item> requests,
        @Valid
        Context context) {

    public DecisionRequest toDomain() {
        return new DecisionRequest(
                requests.stream().map(Item::toDomain).toList(),
                DecisionMode.ALL,
                true);
    }

    public DecisionContext toDomain(AuthorizationSubject subject) {
        Context overrides = context;
        return new DecisionContext(
                appId,
                subject.instId(),
                userId,
                overrides != null && overrides.username() != null
                        ? overrides.username() : subject.username(),
                overrides != null && overrides.displayName() != null
                        ? overrides.displayName() : subject.displayName(),
                overrides != null && overrides.departmentId() != null
                        ? overrides.departmentId() : subject.departmentId(),
                overrides == null ? null : overrides.sessionId(),
                overrides != null && overrides.administrator() != null
                        ? overrides.administrator() : subject.administrator(),
                overrides != null && overrides.subjectEnabled() != null
                        ? overrides.subjectEnabled() : subject.enabled());
    }

    public record Item(
            @NotBlank
            @Size(max = 200)
            @Pattern(regexp = "^[a-z][a-z0-9_.:-]{1,199}$")
            String code,
            @Valid
            Data data) {

        public DecisionItem toDomain() {
            return new DecisionItem(code, data == null ? null : data.toDomain());
        }
    }

    public record Data(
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
                            : attributes.stream()
                                    .map(ResourceAttribute::toDomain)
                                    .toList());
        }
    }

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

    public record AttributeValue(
            @NotBlank
            @Pattern(regexp = "STRING|NUMBER|BOOLEAN|STRING_LIST")
            String type,
            @NotNull
            String value) {

        public cn.tolim.brainid.communal.data.authz.decision.AttributeValue toDomain() {
            return new cn.tolim.brainid.communal.data.authz.decision.AttributeValue(type, value);
        }
    }

    public record Context(
            String username,
            String displayName,
            String departmentId,
            String sessionId,
            Boolean administrator,
            Boolean subjectEnabled) {
    }
}
