package cn.tolim.brainid.protocol.scim.domain;

import java.util.Locale;
import java.util.Optional;

public enum ScimGroupAttribute {

    ID("id"),
    DISPLAY_NAME("displayName");

    private final String attributeName;

    ScimGroupAttribute(String attributeName) {
        this.attributeName = attributeName;
    }

    public String attributeName() {
        return attributeName;
    }

    public static Optional<ScimGroupAttribute> fromName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.toLowerCase(Locale.ROOT);
        for (ScimGroupAttribute attribute : values()) {
            if (attribute.attributeName.toLowerCase(Locale.ROOT).equals(normalized)) {
                return Optional.of(attribute);
            }
        }
        return Optional.empty();
    }
}