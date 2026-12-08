package cn.tolim.brainid.core.tenant.domain;

public enum OrgUnitStatus {

    ACTIVE("active"),
    DISABLED("disabled");

    private final String databaseValue;

    OrgUnitStatus(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String databaseValue() {
        return databaseValue;
    }

    public static OrgUnitStatus fromDatabase(String value) {
        return switch (value) {
            case "active" -> ACTIVE;
            case "disabled" -> DISABLED;
            default -> throw new IllegalArgumentException("unknown org unit status: " + value);
        };
    }
}