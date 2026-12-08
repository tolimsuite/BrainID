package cn.tolim.brainid.protocol.scim.domain;

import java.util.Locale;
import java.util.Optional;

public enum ScimPatchTarget {

    USER_NAME("username"),
    DISPLAY_NAME("displayname"),
    ACTIVE("active"),
    EXTERNAL_ID("externalid"),
    MEMBERS("members");

    private final String pathName;

    ScimPatchTarget(String pathName) {
        this.pathName = pathName;
    }

    public String pathName() {
        return pathName;
    }

    public static Optional<ScimPatchTarget> fromPath(String path) {
        if (path == null) {
            return Optional.empty();
        }
        String normalized = path.strip().toLowerCase(Locale.ROOT);
        for (ScimPatchTarget target : values()) {
            if (target.pathName.equals(normalized)) {
                return Optional.of(target);
            }
        }
        return Optional.empty();
    }
}