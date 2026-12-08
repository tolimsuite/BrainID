package cn.tolim.brainid.core.identity.domain;

public enum AccountStatus {

    ACTIVE("active"),
    DISABLED("disabled");

    private final String databaseValue;

    AccountStatus(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String databaseValue() {
        return databaseValue;
    }

    public static AccountStatus fromDatabase(String value) {
        return switch (value) {
            case "active" -> ACTIVE;
            case "disabled" -> DISABLED;
            default -> throw new IllegalArgumentException("unknown account status: " + value);
        };
    }
}