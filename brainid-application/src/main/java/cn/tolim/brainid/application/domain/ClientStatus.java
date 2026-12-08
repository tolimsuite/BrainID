package cn.tolim.brainid.application.domain;

public enum ClientStatus {

    ACTIVE("active"),
    DISABLED("disabled");

    private final String databaseValue;

    ClientStatus(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    public String databaseValue() {
        return databaseValue;
    }

    public static ClientStatus fromDatabase(String value) {
        return switch (value) {
            case "active" -> ACTIVE;
            case "disabled" -> DISABLED;
            default -> throw new IllegalArgumentException("unknown client status: " + value);
        };
    }
}