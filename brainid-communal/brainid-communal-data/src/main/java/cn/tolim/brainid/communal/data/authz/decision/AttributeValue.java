package cn.tolim.brainid.communal.data.authz.decision;

import java.util.List;
import java.util.Set;

public record AttributeValue(String type, String value) {

    public static final String STRING = "STRING";
    public static final String NUMBER = "NUMBER";
    public static final String BOOLEAN = "BOOLEAN";
    public static final String STRING_LIST = "STRING_LIST";

    private static final Set<String> TYPES = Set.of(STRING, NUMBER, BOOLEAN, STRING_LIST);

    public AttributeValue {
        if (type == null) {
            throw new IllegalArgumentException("type must not be null");
        }
        if (!TYPES.contains(type)) {
            throw new IllegalArgumentException("type must be one of " + TYPES + ": " + type);
        }
        if (value == null) {
            throw new IllegalArgumentException("value must not be null");
        }
    }

    public static AttributeValue of(String value) {
        return new AttributeValue(STRING, value);
    }

    public static AttributeValue of(Number value) {
        if (value == null) {
            throw new IllegalArgumentException("value must not be null");
        }
        return new AttributeValue(NUMBER, value.toString());
    }

    public static AttributeValue of(Boolean value) {
        if (value == null) {
            throw new IllegalArgumentException("value must not be null");
        }
        return new AttributeValue(BOOLEAN, value.toString());
    }

    public static AttributeValue of(List<String> values) {
        if (values == null) {
            throw new IllegalArgumentException("values must not be null");
        }
        return new AttributeValue(STRING_LIST, String.join(",", List.copyOf(values)));
    }
}
