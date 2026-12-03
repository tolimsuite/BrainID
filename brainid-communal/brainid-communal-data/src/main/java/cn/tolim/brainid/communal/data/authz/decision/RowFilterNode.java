package cn.tolim.brainid.communal.data.authz.decision;

import java.util.List;

public record RowFilterNode(
        List<RowFilterNode> all,
        List<RowFilterNode> any,
        String field,
        FilterOperator op,
        List<AttributeValue> values) {

    public RowFilterNode {
        boolean allNode = all != null;
        boolean anyNode = any != null;
        boolean conditionNode = field != null || op != null || values != null;
        if ((allNode ? 1 : 0) + (anyNode ? 1 : 0) + (conditionNode ? 1 : 0) != 1) {
            throw new IllegalArgumentException("exactly one of all, any, or condition must be defined");
        }
        if (conditionNode && (field == null || op == null || values == null)) {
            throw new IllegalArgumentException("condition requires field, op, and values");
        }
        if (all != null) {
            all = List.copyOf(all);
        }
        if (any != null) {
            any = List.copyOf(any);
        }
        if (values != null) {
            values = List.copyOf(values);
        }
    }

    public static RowFilterNode all(List<RowFilterNode> children) {
        return new RowFilterNode(children, null, null, null, null);
    }

    public static RowFilterNode any(List<RowFilterNode> children) {
        return new RowFilterNode(null, children, null, null, null);
    }

    public static RowFilterNode condition(
            String field,
            FilterOperator op,
            List<AttributeValue> values) {
        return new RowFilterNode(null, null, field, op, values);
    }
}
