package cn.tolim.brainid.core.tenant.domain;

public enum TenantMemberStatus {

    ACTIVE("active"),
    DISABLED("disabled");

    private final String databaseValue;

    TenantMemberStatus(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String databaseValue() {
        return databaseValue;
    }

    public static TenantMemberStatus fromDatabase(String value) {
        return switch (value) {
            case "active" -> ACTIVE;
            case "disabled" -> DISABLED;
            default -> throw new IllegalArgumentException("unknown tenant member status: " + value);
        };
    }
}