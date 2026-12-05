package cn.tolim.brainid.communal.data.risk;

public enum RiskLevel {

    LOW,
    MEDIUM,
    HIGH;

    public static RiskLevel of(String value) {
        for (RiskLevel level : values()) {
            if (level.name().equalsIgnoreCase(value)) {
                return level;
            }
        }
        throw new IllegalArgumentException("Unknown risk level: " + value);
    }
}