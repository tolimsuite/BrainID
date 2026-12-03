package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.data.authz.decision.ColumnMask;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.RowFilterNode;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Set;

public class DataPolicyUpdateRequestDeserializer
        extends StrictDataPolicyDeserializer<DataPolicyUpdateRequest> {

    public DataPolicyUpdateRequestDeserializer() {
        super(DataPolicyUpdateRequest.class, Set.of(
                "id", "appId", "dataset", "action", "subjectType", "subjectId",
                "effect", "priority", "conditions", "scope", "rowFilter",
                "columnMasks", "status"));
    }

    @Override
    protected DataPolicyUpdateRequest build(JsonNode root, DeserializationContext context)
            throws JacksonException {
        return new DataPolicyUpdateRequest(
                value(root, "id", String.class, context),
                value(root, "appId", String.class, context),
                value(root, "dataset", String.class, context),
                value(root, "action", String.class, context),
                value(root, "subjectType", DataPolicySubjectType.class, context),
                value(root, "subjectId", String.class, context),
                value(root, "effect", DataPolicyEffect.class, context),
                value(root, "priority", Integer.class, context),
                value(root, "conditions",
                        new TypeReference<List<DataPolicyCondition>>() {
                        }, context),
                value(root, "scope", DataScope.class, context),
                value(root, "rowFilter", RowFilterNode.class, context),
                value(root, "columnMasks",
                        new TypeReference<List<ColumnMask>>() {
                        }, context),
                value(root, "status", Integer.class, context));
    }
}
