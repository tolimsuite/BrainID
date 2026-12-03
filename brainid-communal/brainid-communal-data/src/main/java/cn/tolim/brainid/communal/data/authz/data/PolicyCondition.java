package cn.tolim.brainid.communal.data.authz.data;

import cn.tolim.brainid.communal.data.authz.decision.AttributeValue;
import cn.tolim.brainid.communal.data.authz.decision.FilterOperator;

import java.util.List;

public record PolicyCondition(
        PolicyConditionSource source,
        String field,
        FilterOperator op,
        List<AttributeValue> values) {

    public static final int MAX_VALUES = 2000;

    public PolicyCondition {
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }
        if (field == null || field.isBlank()) {
            throw new IllegalArgumentException("field must not be null or blank");
        }
        if (op == null) {
            throw new IllegalArgumentException("op must not be null");
        }
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException("values must not be null or empty");
        }
        if (values.size() > MAX_VALUES) {
            throw new IllegalArgumentException(
                    "values must not contain more than " + MAX_VALUES + " entries");
        }
        values = List.copyOf(values);
    }
}
