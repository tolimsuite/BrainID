package cn.tolim.brainid.protocol.scim.domain;

import java.util.Locale;
import java.util.Optional;

public enum ScimFilterOperator {

    EQ("eq"),
    CO("co");

    private final String operatorName;

    ScimFilterOperator(String operatorName) {
        this.operatorName = operatorName;
    }

    public String operatorName() {
        return operatorName;
    }

    public static Optional<ScimFilterOperator> fromName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.toLowerCase(Locale.ROOT);
        for (ScimFilterOperator operator : values()) {
            if (operator.operatorName.equals(normalized)) {
                return Optional.of(operator);
            }
        }
        return Optional.empty();
    }
}