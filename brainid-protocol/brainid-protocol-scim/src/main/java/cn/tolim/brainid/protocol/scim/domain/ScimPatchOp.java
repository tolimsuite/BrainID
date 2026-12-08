package cn.tolim.brainid.protocol.scim.domain;

import java.util.Locale;
import java.util.Optional;

public enum ScimPatchOp {

    ADD("add"),
    REPLACE("replace"),
    REMOVE("remove");

    private final String operationName;

    ScimPatchOp(String operationName) {
        this.operationName = operationName;
    }

    public String operationName() {
        return operationName;
    }

    public static Optional<ScimPatchOp> fromName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.strip().toLowerCase(Locale.ROOT);
        for (ScimPatchOp operation : values()) {
            if (operation.operationName.equals(normalized)) {
                return Optional.of(operation);
            }
        }
        return Optional.empty();
    }
}