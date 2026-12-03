package cn.tolim.brainid.platform.sdk.model;

public record AttributeValue(AttributeType type, String value) {

    public AttributeValue {
        if (type == null) {
            throw new IllegalArgumentException("type is required");
        }
        if (value == null) {
            throw new IllegalArgumentException("value is required");
        }
    }

    public static AttributeValue string(String value) {
        return new AttributeValue(AttributeType.STRING, value);
    }

    public static AttributeValue number(Number value) {
        if (value == null) {
            throw new IllegalArgumentException("value is required");
        }
        return new AttributeValue(AttributeType.NUMBER, value.toString());
    }

    public static AttributeValue bool(boolean value) {
        return new AttributeValue(AttributeType.BOOLEAN, Boolean.toString(value));
    }

    public static AttributeValue stringList(String value) {
        return new AttributeValue(AttributeType.STRING_LIST, value);
    }
}
