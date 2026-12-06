package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.error.ValidationException;

import java.util.Locale;
import java.util.Set;

public final class PolicyAdapterValidator {

    public static final String TYPE_DATABASE = "database";

    public static final Set<String> ALLOWED_TABLES = Set.of("brainid_policy");

    private static final String TABLE_PREFIX = "brainid_";

    private PolicyAdapterValidator() {
    }

    public record PolicyAdapterTarget(String type, String tableName) {
    }

    public static PolicyAdapterTarget validate(String type, String tableName) {
        String normalizedType = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        if (!TYPE_DATABASE.equals(normalizedType)) {
            throw new ValidationException("POLICY_ADAPTER_TYPE_INVALID",
                    "Policy adapter type must be " + TYPE_DATABASE + ": " + type);
        }
        String normalizedTable = tableName == null ? "" : tableName.trim();
        if (!normalizedTable.startsWith(TABLE_PREFIX)
                || !ALLOWED_TABLES.contains(normalizedTable)) {
            throw new ValidationException("POLICY_ADAPTER_TABLE_INVALID",
                    "Policy adapter table must be " + ALLOWED_TABLES
                            + " with the brainid_ prefix: " + tableName);
        }
        return new PolicyAdapterTarget(normalizedType, normalizedTable);
    }
}