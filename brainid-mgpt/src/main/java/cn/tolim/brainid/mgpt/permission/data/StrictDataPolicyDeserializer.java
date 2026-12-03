package cn.tolim.brainid.mgpt.permission.data;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

import java.util.Set;

abstract class StrictDataPolicyDeserializer<T> extends ValueDeserializer<T> {

    private static final Set<String> CONDITION_FIELDS =
            Set.of("source", "field", "op", "values");
    private static final Set<String> ATTRIBUTE_FIELDS = Set.of("type", "value");
    private static final Set<String> ROW_FILTER_FIELDS =
            Set.of("all", "any", "field", "op", "values");
    private static final Set<String> COLUMN_MASK_FIELDS =
            Set.of("column", "strategy", "keepPrefix", "keepSuffix", "mask");

    private final Class<T> targetType;
    private final Set<String> fields;

    protected StrictDataPolicyDeserializer(Class<T> targetType, Set<String> fields) {
        this.targetType = targetType;
        this.fields = fields;
    }

    @Override
    public T deserialize(JsonParser parser, DeserializationContext context)
            throws JacksonException {
        JsonNode root = context.readTree(parser);
        if (root == null || !root.isObject()) {
            throw context.weirdStringException(
                    root == null ? "null" : root.toString(),
                    targetType,
                    "Request body must be a JSON object");
        }
        validateObject(root, fields, "request", context);
        validateChildren(root, context);
        return build(root, context);
    }

    protected abstract T build(JsonNode root, DeserializationContext context)
            throws JacksonException;

    protected final <V> V value(JsonNode root, String name, Class<V> type,
                                DeserializationContext context)
            throws JacksonException {
        JsonNode field = root.get(name);
        return field == null || field.isNull()
                ? null : context.readTreeAsValue(
                        field, context.getTypeFactory().constructType(type));
    }

    protected final <V> V value(JsonNode root, String name, TypeReference<V> type,
                                DeserializationContext context)
            throws JacksonException {
        JsonNode field = root.get(name);
        return field == null || field.isNull()
                ? null : context.readTreeAsValue(
                        field, context.getTypeFactory().constructType(type));
    }

    private void validateChildren(JsonNode root, DeserializationContext context)
            throws JacksonException {
        validateConditions(root.get("conditions"), context);
        validateRowFilter(root.get("rowFilter"), "rowFilter", context);
        validateColumnMasks(root.get("columnMasks"), context);
    }

    private void validateConditions(JsonNode conditions, DeserializationContext context)
            throws JacksonException {
        if (conditions == null || !conditions.isArray()) {
            return;
        }
        for (int index = 0; index < conditions.size(); index++) {
            JsonNode condition = conditions.get(index);
            String path = "conditions[" + index + "]";
            validateObject(condition, CONDITION_FIELDS, path, context);
            if (condition != null) {
                validateAttributes(condition.get("values"),
                        path + ".values", context);
            }
        }
    }

    private void validateRowFilter(JsonNode node, String path,
                                   DeserializationContext context)
            throws JacksonException {
        if (node == null || !node.isObject()) {
            return;
        }
        validateObject(node, ROW_FILTER_FIELDS, path, context);
        validateRowFilterChildren(node.get("all"), path + ".all", context);
        validateRowFilterChildren(node.get("any"), path + ".any", context);
        validateAttributes(node.get("values"), path + ".values", context);
    }

    private void validateRowFilterChildren(JsonNode children, String path,
                                           DeserializationContext context)
            throws JacksonException {
        if (children == null || !children.isArray()) {
            return;
        }
        for (int index = 0; index < children.size(); index++) {
            validateRowFilter(children.get(index),
                    path + "[" + index + "]", context);
        }
    }

    private void validateColumnMasks(JsonNode masks, DeserializationContext context)
            throws JacksonException {
        if (masks == null || !masks.isArray()) {
            return;
        }
        for (int index = 0; index < masks.size(); index++) {
            validateObject(masks.get(index), COLUMN_MASK_FIELDS,
                    "columnMasks[" + index + "]", context);
        }
    }

    private void validateAttributes(JsonNode values, String path,
                                    DeserializationContext context)
            throws JacksonException {
        if (values == null || !values.isArray()) {
            return;
        }
        for (int index = 0; index < values.size(); index++) {
            validateObject(values.get(index), ATTRIBUTE_FIELDS,
                    path + "[" + index + "]", context);
        }
    }

    private void validateObject(JsonNode node, Set<String> allowed, String path,
                                DeserializationContext context)
            throws JacksonException {
        if (node == null || !node.isObject()) {
            return;
        }
        for (String name : node.propertyNames()) {
            if (!allowed.contains(name)) {
                throw context.weirdStringException(
                        path + "." + name,
                        targetType,
                        "Unknown property: " + name);
            }
        }
    }
}
