package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.apache.commons.lang3.StringUtils;

import java.util.Locale;
import java.util.regex.Pattern;

public record JdbcSourceSpec(String driverClass, String url, String username, String query) {

    private static final Pattern TABLE_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_$.]*");

    public static JdbcSourceSpec of(String driverClass, String url, String username, String query,
                                    String table) {
        String driver = required(driverClass, "MIGRATION_JDBC_DRIVER_REQUIRED",
                "A JDBC driver class is required");
        String sourceUrl = required(url, "MIGRATION_JDBC_URL_REQUIRED",
                "A JDBC connection URL is required");
        String sourceUsername = required(username, "MIGRATION_JDBC_USERNAME_REQUIRED",
                "A JDBC user name is required");
        String statement = StringUtils.isNotBlank(query) ? query.trim() : tableQuery(table);
        return new JdbcSourceSpec(driver, sourceUrl, sourceUsername, readOnly(statement));
    }

    private static String tableQuery(String table) {
        String name = required(table, "MIGRATION_JDBC_QUERY_REQUIRED",
                "A JDBC query or table name is required");
        if (!TABLE_NAME.matcher(name).matches()) {
            throw new ValidationException("MIGRATION_JDBC_TABLE_INVALID",
                    "The JDBC table name is not a plain SQL identifier: " + name);
        }
        return "select * from " + name;
    }

    private static String required(String value, String code, String message) {
        if (StringUtils.isBlank(value)) {
            throw new ValidationException(code, message);
        }
        return value.trim();
    }

    private static String readOnly(String query) {
        String lower = query.toLowerCase(Locale.ROOT);
        // A migration must not write to the source, so only a single read-only statement is accepted.
        if (!lower.startsWith("select") && !lower.startsWith("with")) {
            throw new ValidationException("MIGRATION_JDBC_QUERY_NOT_READ_ONLY",
                    "A JDBC migration query must start with SELECT or WITH");
        }
        if (query.contains(";")) {
            throw new ValidationException("MIGRATION_JDBC_QUERY_NOT_READ_ONLY",
                    "A JDBC migration query must be a single statement");
        }
        return query;
    }
}