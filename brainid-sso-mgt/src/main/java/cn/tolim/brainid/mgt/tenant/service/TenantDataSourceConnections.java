package cn.tolim.brainid.mgt.tenant.service;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.Set;

final class TenantDataSourceConnections {

    static final Set<String> SSL_MODES =
            Set.of("disable", "allow", "prefer", "require", "verify-ca", "verify-full");

    private TenantDataSourceConnections() {
    }

    static String jdbcUrl(
            String host, int port, String database, String schema, int timeoutMs, String sslMode) {
        StringBuilder url = new StringBuilder("jdbc:postgresql://")
                .append(host).append(':').append(port).append('/').append(database)
                .append("?connectTimeout=").append(timeoutMs)
                .append("&socketTimeout=").append(timeoutMs)
                .append("&sslmode=").append(sslMode);
        if (schema != null && !schema.isBlank()) {
            url.append("&currentSchema=").append(schema);
        }
        return url.toString();
    }

    static void test(String jdbcUrl, String username, String password) throws SQLException {
        Properties properties = new Properties();
        properties.setProperty("user", username);
        properties.setProperty("password", password);
        try (Connection connection = DriverManager.getConnection(jdbcUrl, properties);
             Statement statement = connection.createStatement()) {
            statement.execute("SELECT 1");
        }
    }
}