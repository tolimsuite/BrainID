package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.data.authz.decision.AttributeValue;
import cn.tolim.brainid.communal.data.authz.decision.FilterOperator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record DataPolicyCondition(
        @NotNull
        DataPolicyConditionSource source,
        @NotBlank
        @Size(max = 64)
        String field,
        @NotNull
        FilterOperator op,
        @NotEmpty
        @Size(max = 2000)
        List<@NotNull AttributeValue> values) {
}
