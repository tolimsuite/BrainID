package cn.tolim.brainid.communal.data.config;

import java.util.List;
import java.util.Locale;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "brainid.data")
public record DataProperties(long nodeId, boolean sqlLogging, Permission permission) {

    public static final long MIN_NODE_ID = 0;
    public static final long MAX_NODE_ID = 1023;

    public DataProperties {
        if (nodeId < MIN_NODE_ID || nodeId > MAX_NODE_ID) {
            throw new IllegalArgumentException(
                    "brainid.data.nodeId must be between " + MIN_NODE_ID + " and " + MAX_NODE_ID + ": " + nodeId);
        }
        permission = permission == null ? new Permission(false, List.of()) : permission;
    }

    public record Permission(boolean enabled, List<String> tenantTables) {

        public Permission {
            tenantTables = normalize(tenantTables);
            if (enabled && tenantTables.isEmpty()) {
                throw new IllegalArgumentException(
                        "brainid.data.permission.tenant-tables must name at least one table when enabled");
            }
        }

        private static List<String> normalize(List<String> tenantTables) {
            if (tenantTables == null) {
                return List.of();
            }
            return tenantTables.stream()
                    .map(Permission::normalizeTable)
                    .distinct()
                    .toList();
        }

        private static String normalizeTable(String table) {
            if (table == null || table.isBlank()) {
                throw new IllegalArgumentException(
                        "brainid.data.permission.tenant-tables must not contain blank table names");
            }
            return table.toLowerCase(Locale.ROOT);
        }
    }
}