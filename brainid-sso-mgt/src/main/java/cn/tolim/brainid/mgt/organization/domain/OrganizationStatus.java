package cn.tolim.brainid.mgt.organization.domain;

import java.util.Locale;

public enum OrganizationStatus {
    INHERIT("inherit"),
    NORMAL("normal"),
    DISABLED("disabled");

    private final String value;

    OrganizationStatus(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public static OrganizationStatus fromValue(String raw) {
        String normalized = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        for (OrganizationStatus status : values()) {
            if (status.value.equals(normalized)) {
                return status;
            }
        }
        throw new IllegalArgumentException("unsupported organization status: " + raw);
    }
}