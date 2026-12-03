package cn.tolim.brainid.communal.data.authz.decision;

public record ResourceAttribute(String name, AttributeValue value) {

    public ResourceAttribute {
        if (name == null) {
            throw new IllegalArgumentException("name must not be null");
        }
        if (value == null) {
            throw new IllegalArgumentException("value must not be null");
        }
    }
}
