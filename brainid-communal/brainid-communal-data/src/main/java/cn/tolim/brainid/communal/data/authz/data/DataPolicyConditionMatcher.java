package cn.tolim.brainid.communal.data.authz.data;

import cn.tolim.brainid.communal.data.authz.decision.AttributeValue;
import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.authz.decision.DataRequest;
import cn.tolim.brainid.communal.data.authz.decision.FilterOperator;
import cn.tolim.brainid.communal.data.authz.decision.ResourceAttribute;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class DataPolicyConditionMatcher {

    private DataPolicyConditionMatcher() {
    }

    static boolean matches(
            List<PolicyCondition> conditions,
            DecisionContext context,
            DataRequest request) {
        if (conditions.isEmpty()) {
            return true;
        }
        Map<String, AttributeValue> resources = resourceAttributes(request);
        for (PolicyCondition condition : conditions) {
            if (!matches(condition, context, request, resources)) {
                return false;
            }
        }
        return true;
    }

    private static boolean matches(
            PolicyCondition condition,
            DecisionContext context,
            DataRequest request,
            Map<String, AttributeValue> resources) {
        if (!condition.source().supports(condition.field())) {
            return false;
        }
        AttributeValue actual = switch (condition.source()) {
            case SUBJECT -> subjectValue(context, condition.field());
            case RESOURCE -> resources.get(resourceField(condition.field()));
            case CONTEXT -> contextValue(context, request, condition.field());
        };
        if (actual == null) {
            return false;
        }
        return compare(condition.op(), actual, condition.values());
    }

    private static AttributeValue subjectValue(DecisionContext context, String field) {
        return switch (field) {
            case "userId" -> text(context.userId());
            case "username" -> text(context.username());
            case "displayName" -> text(context.displayName());
            case "departmentId" -> text(context.departmentId());
            case "instId" -> text(context.instId());
            case "administrator" -> AttributeValue.of(context.administrator());
            case "enabled" -> AttributeValue.of(context.subjectEnabled());
            default -> null;
        };
    }

    private static AttributeValue contextValue(
            DecisionContext context,
            DataRequest request,
            String field) {
        return switch (field) {
            case "dataset" -> text(request.dataset());
            case "action" -> text(request.action());
            case "sessionId" -> text(context.sessionId());
            default -> null;
        };
    }

    private static AttributeValue text(String value) {
        return value == null ? null : AttributeValue.of(value);
    }

    private static Map<String, AttributeValue> resourceAttributes(DataRequest request) {
        Map<String, AttributeValue> values = new LinkedHashMap<>();
        for (ResourceAttribute attribute : request.attributes()) {
            values.putIfAbsent(attribute.name(), attribute.value());
        }
        return values;
    }

    private static String resourceField(String field) {
        return field.startsWith("resource.")
                ? field.substring("resource.".length())
                : field;
    }

    private static boolean compare(
            FilterOperator op,
            AttributeValue actual,
            List<AttributeValue> expected) {
        return switch (op) {
            case EQ, IN -> matchesAny(actual, expected);
            case NE -> !matchesAny(actual, expected);
            case NOT_IN -> !matchesAny(actual, expected);
            case GT -> numericAny(actual, expected, comparison -> comparison > 0);
            case GE -> numericAny(actual, expected, comparison -> comparison >= 0);
            case LT -> numericAny(actual, expected, comparison -> comparison < 0);
            case LE -> numericAny(actual, expected, comparison -> comparison <= 0);
            case CONTAINS -> containsAny(actual, expected);
        };
    }

    private static boolean matchesAny(
            AttributeValue actual,
            List<AttributeValue> expected) {
        for (AttributeValue candidate : expected) {
            if (sameValue(actual, candidate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sameValue(AttributeValue left, AttributeValue right) {
        if (AttributeValue.STRING_LIST.equals(left.type())
                || AttributeValue.STRING_LIST.equals(right.type())) {
            return listContains(left, right);
        }
        if (AttributeValue.NUMBER.equals(left.type())
                && AttributeValue.NUMBER.equals(right.type())) {
            return number(left.value()).compareTo(number(right.value())) == 0;
        }
        if (AttributeValue.BOOLEAN.equals(left.type())
                && AttributeValue.BOOLEAN.equals(right.type())) {
            return Boolean.parseBoolean(left.value())
                    == Boolean.parseBoolean(right.value());
        }
        return left.type().equals(right.type())
                && left.value().equals(right.value());
    }

    private static boolean listContains(AttributeValue left, AttributeValue right) {
        if (AttributeValue.STRING_LIST.equals(left.type())
                && AttributeValue.STRING_LIST.equals(right.type())) {
            List<String> leftValues = stringList(left.value());
            List<String> rightValues = stringList(right.value());
            return leftValues.containsAll(rightValues);
        }
        if (AttributeValue.STRING_LIST.equals(left.type())) {
            return stringList(left.value()).contains(right.value());
        }
        if (AttributeValue.STRING_LIST.equals(right.type())) {
            return stringList(right.value()).contains(left.value());
        }
        return false;
    }

    private static boolean numericAny(
            AttributeValue actual,
            List<AttributeValue> expected,
            java.util.function.IntPredicate predicate) {
        if (!AttributeValue.NUMBER.equals(actual.type())) {
            return false;
        }
        BigDecimal actualNumber = number(actual.value());
        for (AttributeValue candidate : expected) {
            if (AttributeValue.NUMBER.equals(candidate.type())
                    && predicate.test(actualNumber.compareTo(number(candidate.value())))) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAny(
            AttributeValue actual,
            List<AttributeValue> expected) {
        for (AttributeValue candidate : expected) {
            if (contains(actual, candidate)) {
                return true;
            }
        }
        return false;
    }

    private static boolean contains(AttributeValue actual, AttributeValue expected) {
        if (AttributeValue.STRING_LIST.equals(actual.type())) {
            return stringList(actual.value()).contains(expected.value());
        }
        if (AttributeValue.STRING.equals(actual.type())) {
            return actual.value().contains(expected.value());
        }
        return false;
    }

    private static BigDecimal number(String value) {
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "NUMBER attribute is not numeric: '" + value + "'", exception);
        }
    }

    private static List<String> stringList(String value) {
        if (value.isEmpty()) {
            return List.of();
        }
        return List.of(value.split(",", -1));
    }
}
