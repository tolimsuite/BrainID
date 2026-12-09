package cn.tolim.brainid.mgt.usergroup.domain;

import java.util.Locale;

public enum UserGroupStatus {
    NORMAL("normal"),
    DISABLED("disabled");

    private final String value;

    UserGroupStatus(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public static UserGroupStatus fromValue(String raw) {
        String normalized = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        for (UserGroupStatus status : values()) {
            if (status.value.equals(normalized)) {
                return status;
            }
        }
        throw new IllegalArgumentException("unsupported user group status: " + raw);
    }
}