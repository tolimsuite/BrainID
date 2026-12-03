package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.data.authz.decision.ColumnMask;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.RowFilterNode;

import java.time.OffsetDateTime;
import java.util.List;

public record DataPolicyView(
        String id,
        String instId,
        String appId,
        String dataset,
        String action,
        DataPolicySubjectType subjectType,
        String subjectId,
        DataPolicyEffect effect,
        int priority,
        List<DataPolicyCondition> conditions,
        DataScope scope,
        RowFilterNode rowFilter,
        List<ColumnMask> columnMasks,
        int status,
        String createdBy,
        OffsetDateTime createdDate,
        String modifiedBy,
        OffsetDateTime modifiedDate) {
}
