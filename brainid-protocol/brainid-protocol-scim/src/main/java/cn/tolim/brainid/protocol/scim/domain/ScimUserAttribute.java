package cn.tolim.brainid.protocol.scim.domain;

import java.util.Locale;
import java.util.Optional;

public enum ScimUserAttribute {

    ID("id"),
    USER_NAME("userName"),
    EXTERNAL_ID("externalId"),
    DISPLAY_NAME("displayName"),
    ACTIVE("active");

    private final String attributeName;

    ScimUserAttribute(String attributeName) {
        this.attributeName = attributeName;
    }

    public String attributeName() {
        return attributeName;
    }

    public static Optional<ScimUserAttribute> fromName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.toLowerCase(Locale.ROOT);
        for (ScimUserAttribute attribute : values()) {
            if (attribute.attributeName.toLowerCase(Locale.ROOT).equals(normalized)) {
                return Optional.of(attribute);
            }
        }
        return Optional.empty();
    }
}