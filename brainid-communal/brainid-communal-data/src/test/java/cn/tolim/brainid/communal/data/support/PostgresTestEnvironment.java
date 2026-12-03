package cn.tolim.brainid.communal.data.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;

public final class PostgresTestEnvironment {

    private static final Logger LOG = LoggerFactory.getLogger(PostgresTestEnvironment.class);
    private static final String SCHEMA = setting(
            "BRAINID_TEST_DATABASE_SCHEMA", "brainid.test.database.schema", "public");
    private static final Database DATABASE = Database.fromSettings();

    private PostgresTestEnvironment() {
    }

    public static boolean externalDatabaseConfigured() {
        return setting("BRAINID_TEST_DATABASE_URL", "brainid.test.database.url") != null;
    }

    public static DataSource dataSource() {
        return DATABASE.dataSource();
    }

    private static String setting(String environmentName, String propertyName, String defaultValue) {
        String value = setting(environmentName, propertyName);
        return value == null ? defaultValue : value;
    }

    private static String setting(String environmentName, String propertyName) {
        String value = System.getenv(environmentName);
        if (value == null || value.isBlank()) {
            value = System.getProperty(propertyName);
        }
        return value == null || value.isBlank() ? null : value;
    }

    private static String requiredSetting(String environmentName, String propertyName) {
        String value = setting(environmentName, propertyName);
        if (value == null) {
            throw new IllegalStateException(
                    environmentName + " must be configured for database integration tests");
        }
        return value;
    }

    private static final class Database {

        private final String url;
        private final String username;
        private final String password;

        private Database(String url, String username, String password) {
            this.url = url;
            this.username = username;
            this.password = password;
        }

        static Database fromSettings() {
            String url = requiredSetting(
                    "BRAINID_TEST_DATABASE_URL", "brainid.test.database.url");
            String username = requiredSetting(
                    "BRAINID_TEST_DATABASE_USERNAME", "brainid.test.database.username");
            String password = requiredSetting(
                    "BRAINID_TEST_DATABASE_PASSWORD", "brainid.test.database.password");
            LOG.info("Using external PostgreSQL test database with schema {}", SCHEMA);
            return new Database(url, username, password);
        }

        DataSource dataSource() {
            String separator = url.contains("?") ? "&" : "?";
            DriverManagerDataSource dataSource = new DriverManagerDataSource();
            dataSource.setDriverClassName("org.postgresql.Driver");
            dataSource.setUrl(url + separator + "currentSchema=" + SCHEMA);
            dataSource.setUsername(username);
            dataSource.setPassword(password);
            return dataSource;
        }
    }
}
