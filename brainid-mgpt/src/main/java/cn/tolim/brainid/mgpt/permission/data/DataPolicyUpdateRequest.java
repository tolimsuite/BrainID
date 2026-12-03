package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.data.authz.decision.ColumnMask;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.RowFilterNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.List;

@JsonDeserialize(using = DataPolicyUpdateRequestDeserializer.class)
public record DataPolicyUpdateRequest(
        @NotBlank
        @Size(max = 50)
        String id,
        @NotBlank
        @Size(max = 45)
        String appId,
        @NotBlank
        @Size(max = 100)
        @Pattern(regexp = "^[a-z][a-z0-9_]{1,63}$")
        String dataset,
        @Size(max = 20)
        String action,
        @NotNull
        DataPolicySubjectType subjectType,
        @NotBlank
        @Size(max = 45)
        String subjectId,
        @NotNull
        DataPolicyEffect effect,
        @Min(0)
        Integer priority,
        @Valid
        List<DataPolicyCondition> conditions,
        @NotNull
        DataScope scope,
        @Valid
        RowFilterNode rowFilter,
        List<@Valid ColumnMask> columnMasks,
        @Min(0)
        Integer status) {
}
