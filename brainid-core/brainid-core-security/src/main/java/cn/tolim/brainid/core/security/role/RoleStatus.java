package cn.tolim.brainid.core.security.role;

public enum RoleStatus {

    ACTIVE("active"),
    DISABLED("disabled");

    private final String databaseValue;

    RoleStatus(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String databaseValue() {
        return databaseValue;
    }

    public static RoleStatus fromDatabase(String value) {
        return switch (value) {
            case "active" -> ACTIVE;
            case "disabled" -> DISABLED;
            default -> throw new IllegalArgumentException("unknown role status: " + value);
        };
    }
}