package cn.tolim.brainid.core.tenant.domain;

public enum TenantStatus {

    ACTIVE("active"),
    DISABLED("disabled");

    private final String databaseValue;

    TenantStatus(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String databaseValue() {
        return databaseValue;
    }

    public static TenantStatus fromDatabase(String value) {
        return switch (value) {
            case "active" -> ACTIVE;
            case "disabled" -> DISABLED;
            default -> throw new IllegalArgumentException("unknown tenant status: " + value);
        };
    }
}