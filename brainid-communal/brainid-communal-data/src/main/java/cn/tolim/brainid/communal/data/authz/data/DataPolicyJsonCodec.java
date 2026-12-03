package cn.tolim.brainid.communal.data.authz.data;

import cn.tolim.brainid.communal.data.authz.decision.AttributeValue;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMask;
import cn.tolim.brainid.communal.data.authz.decision.ColumnMaskStrategy;
import cn.tolim.brainid.communal.data.authz.decision.DataScope;
import cn.tolim.brainid.communal.data.authz.decision.FilterOperator;
import cn.tolim.brainid.communal.data.authz.decision.RowFilterNode;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class DataPolicyJsonCodec {

    private static final Pattern ACTION =
            Pattern.compile("^(\\*|[a-z][a-z0-9_]{0,19})$");
    private static final Pattern ROW_FIELD =
            Pattern.compile("^[a-z][a-z0-9_]{0,63}$");
    private static final Pattern COLUMN =
            Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]{0,63}$");
    private static final TypeReference<List<PolicyCondition>> CONDITIONS =
            new TypeReference<>() {
            };
    private static final TypeReference<List<ColumnMask>> MASKS =
            new TypeReference<>() {
            };

    private final ObjectMapper mapper = JsonMapper.builder()
            .defaultPropertyInclusion(JsonInclude.Value.construct(
                    JsonInclude.Include.NON_NULL,
                    JsonInclude.Include.ALWAYS))
            .build();

    public String writeConditions(List<PolicyCondition> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return null;
        }
        return write(conditions, "conditions");
    }

    public List<PolicyCondition> readConditions(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        return List.copyOf(read(json, CONDITIONS, "conditions"));
    }

    public String writeRowFilter(RowFilterNode rowFilter) {
        if (rowFilter == null) {
            return null;
        }
        return write(rowFilter, "rowFilter");
    }

    public RowFilterNode readRowFilter(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        return read(json, new TypeReference<>() {
        }, "rowFilter");
    }

    public String writeColumnMasks(List<ColumnMask> columnMasks) {
        if (columnMasks == null || columnMasks.isEmpty()) {
            return null;
        }
        return write(columnMasks, "columnMasks");
    }

    public List<ColumnMask> readColumnMasks(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        return List.copyOf(read(json, MASKS, "columnMasks"));
    }

    public List<PolicyValidationError> validate(
            String action,
            DataScope scope,
            List<PolicyCondition> conditions,
            RowFilterNode rowFilter,
            List<ColumnMask> columnMasks) {
        List<PolicyValidationError> errors = new ArrayList<>();
        validateAction(action, errors);
        validateScope(scope, rowFilter, errors);
        validateConditions(conditions, errors);
        validateRowFilter(rowFilter, "rowFilter", errors);
        validateColumnMasks(columnMasks, errors);
        return List.copyOf(errors);
    }

    private void validateAction(String action, List<PolicyValidationError> errors) {
        if (action != null && !action.isBlank() && !ACTION.matcher(action).matches()) {
            errors.add(new PolicyValidationError(
                    "action", "action must be '*' or match " + ACTION.pattern()));
        }
    }

    private void validateScope(
            DataScope scope,
            RowFilterNode rowFilter,
            List<PolicyValidationError> errors) {
        if (scope == null) {
            errors.add(new PolicyValidationError("scope", "scope is required"));
            return;
        }
        if (scope == DataScope.CUSTOM && rowFilter == null) {
            errors.add(new PolicyValidationError(
                    "rowFilter", "CUSTOM scope requires a rowFilter"));
        }
    }

    private void validateConditions(
            List<PolicyCondition> conditions,
            List<PolicyValidationError> errors) {
        if (conditions == null) {
            return;
        }
        for (int index = 0; index < conditions.size(); index++) {
            PolicyCondition condition = conditions.get(index);
            String path = "conditions[" + index + "]";
            if (condition == null) {
                errors.add(new PolicyValidationError(path, "condition is required"));
                continue;
            }
            if (!condition.source().supports(condition.field())) {
                errors.add(new PolicyValidationError(
                        path + ".field",
                        "field is not supported for " + condition.source()));
            }
            if (condition.values().size() > PolicyCondition.MAX_VALUES) {
                errors.add(new PolicyValidationError(
                        path + ".values",
                        "at most " + PolicyCondition.MAX_VALUES + " values are allowed"));
            }
        }
    }

    private void validateRowFilter(
            RowFilterNode node,
            String path,
            List<PolicyValidationError> errors) {
        if (node == null) {
            return;
        }
        if (node.all() != null) {
            validateChildren(node.all(), path + ".all", errors);
            return;
        }
        if (node.any() != null) {
            validateChildren(node.any(), path + ".any", errors);
            return;
        }
        if (!ROW_FIELD.matcher(node.field()).matches()) {
            errors.add(new PolicyValidationError(
                    path + ".field", "row filter field must be lower snake case"));
        }
        if (node.op() == null) {
            errors.add(new PolicyValidationError(path + ".op", "operator is required"));
        }
        if (node.values() == null || node.values().isEmpty()) {
            errors.add(new PolicyValidationError(
                    path + ".values", "at least one value is required"));
        } else if (node.values().size() > PolicyCondition.MAX_VALUES) {
            errors.add(new PolicyValidationError(
                    path + ".values",
                    "at most " + PolicyCondition.MAX_VALUES + " values are allowed"));
        } else {
            validateValues(node.values(), path + ".values", errors);
        }
    }

    private void validateChildren(
            List<RowFilterNode> children,
            String path,
            List<PolicyValidationError> errors) {
        for (int index = 0; index < children.size(); index++) {
            RowFilterNode child = children.get(index);
            String childPath = path + "[" + index + "]";
            if (child == null) {
                errors.add(new PolicyValidationError(childPath, "node is required"));
            } else {
                validateRowFilter(child, childPath, errors);
            }
        }
    }

    private void validateColumnMasks(
            List<ColumnMask> columnMasks,
            List<PolicyValidationError> errors) {
        if (columnMasks == null) {
            return;
        }
        Set<String> columns = new HashSet<>();
        for (int index = 0; index < columnMasks.size(); index++) {
            ColumnMask mask = columnMasks.get(index);
            String path = "columnMasks[" + index + "]";
            if (mask == null) {
                errors.add(new PolicyValidationError(path, "columnMask is required"));
                continue;
            }
            if (!COLUMN.matcher(mask.column()).matches()) {
                errors.add(new PolicyValidationError(
                        path + ".column", "column must be a valid identifier"));
            }
            if (!columns.add(mask.column())) {
                errors.add(new PolicyValidationError(
                        path + ".column", "column is duplicated: " + mask.column()));
            }
            if (mask.strategy() == ColumnMaskStrategy.MASK
                    && (mask.mask() == null || mask.mask().isBlank())) {
                errors.add(new PolicyValidationError(
                        path + ".mask", "MASK strategy requires a mask value"));
            }
            if (mask.strategy() == ColumnMaskStrategy.PARTIAL) {
                if (mask.keepPrefix() == null || mask.keepPrefix() < 0) {
                    errors.add(new PolicyValidationError(
                            path + ".keepPrefix",
                            "PARTIAL strategy requires a non-negative keepPrefix"));
                }
                if (mask.keepSuffix() == null || mask.keepSuffix() < 0) {
                    errors.add(new PolicyValidationError(
                            path + ".keepSuffix",
                            "PARTIAL strategy requires a non-negative keepSuffix"));
                }
            }
        }
    }

    private void validateValues(
            List<AttributeValue> values,
            String path,
            List<PolicyValidationError> errors) {
        for (int index = 0; index < values.size(); index++) {
            if (values.get(index) == null) {
                errors.add(new PolicyValidationError(
                        path + "[" + index + "]", "value is required"));
            }
        }
    }

    private String write(Object value, String path) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException(
                    "Unable to serialize " + path, exception);
        }
    }

    private <T> T read(String json, TypeReference<T> type, String path) {
        try {
            return mapper.readValue(json, type);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException(
                    "Unable to parse " + path, exception);
        }
    }
}
