package cn.tolim.brainid.communal.data.support;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.flywaydb.core.api.output.MigrateResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;

import javax.sql.DataSource;
import java.util.concurrent.atomic.AtomicBoolean;

public final class PostgresTestEnvironment {

    public static final String MAIN_SCHEMA = "brainid_it_" + ProcessHandle.current().pid();
    private static final Logger LOG = LoggerFactory.getLogger(PostgresTestEnvironment.class);
    private static final Database DATABASE = Database.start();
    private static final AtomicBoolean MIGRATED = new AtomicBoolean();

    private PostgresTestEnvironment() {
    }

    public static DataSource dataSource() {
        return DATABASE.dataSource(MAIN_SCHEMA);
    }

    public static void migrateMainSchema() {
        if (MIGRATED.compareAndSet(false, true)) {
            Migration migration = migrate(MAIN_SCHEMA, MigrationVersion.LATEST, "classpath:db/migration");
            LOG.info("PostgreSQL integration schema {} migrated to version {} with {} migration(s)",
                    MAIN_SCHEMA, migration.version(), migration.executed());
        }
    }

    public static Database database() {
        return DATABASE;
    }

    public static Migration migrate(String schema, MigrationVersion target, String... locations) {
        FluentConfiguration configuration = configuration(schema, locations);
        if (target != null) {
            configuration.target(target);
        }
        Flyway flyway = configuration.load();
        MigrateResult result = flyway.migrate();
        String version = flyway.info().current() == null
                ? "none" : flyway.info().current().getVersion().getVersion();
        return new Migration(flyway, version, result.migrationsExecuted);
    }

    public static Flyway flyway(String schema, String... locations) {
        return configuration(schema, locations).load();
    }

    private static FluentConfiguration configuration(String schema, String... locations) {
        return Flyway.configure()
                .dataSource(DATABASE.jdbcUrl(schema), DATABASE.username(), DATABASE.password())
                .schemas(schema)
                .defaultSchema(schema)
                .createSchemas(true)
                .locations(locations);
    }

    public record Migration(Flyway flyway, String version, int executed) {
    }

    public static final class Database {

        private final String baseUrl;
        private final String username;
        private final String password;
        private final PostgreSQLContainer<?> container;

        private Database(String baseUrl, String username, String password,
                         PostgreSQLContainer<?> container) {
            this.baseUrl = baseUrl;
            this.username = username;
            this.password = password;
            this.container = container;
        }

        static Database start() {
            String externalUrl = setting("BRAINID_TEST_DATABASE_URL", "brainid.test.database.url");
            if (externalUrl != null && !externalUrl.isBlank()) {
                String externalUser = requiredSetting(
                        "BRAINID_TEST_DATABASE_USERNAME", "brainid.test.database.username");
                String externalPassword = requiredSetting(
                        "BRAINID_TEST_DATABASE_PASSWORD", "brainid.test.database.password");
                LOG.info("Using external PostgreSQL test database");
                return new Database(externalUrl, externalUser, externalPassword, null);
            }
            try {
                PostgreSQLContainer<?> container = new PostgreSQLContainer<>("postgres:17-alpine")
                        .withDatabaseName("brainid_test")
                        .withUsername("brainid")
                        .withPassword("brainid");
                container.start();
                Runtime.getRuntime().addShutdownHook(new Thread(container::stop,
                        "postgres-testcontainer-shutdown"));
                LOG.info("Using PostgreSQL Testcontainer {}", container.getDockerImageName());
                return new Database(container.getJdbcUrl(), container.getUsername(),
                        container.getPassword(), container);
            } catch (RuntimeException exception) {
                throw new IllegalStateException(
                        "PostgreSQL integration tests require Docker or "
                                + "BRAINID_TEST_DATABASE_URL/USERNAME/PASSWORD", exception);
            }
        }

        public String jdbcUrl(String schema) {
            String separator = baseUrl.contains("?") ? "&" : "?";
            return baseUrl + separator + "currentSchema=" + schema;
        }

        public DataSource dataSource(String schema) {
            DriverManagerDataSource dataSource = new DriverManagerDataSource();
            dataSource.setDriverClassName("org.postgresql.Driver");
            dataSource.setUrl(jdbcUrl(schema));
            dataSource.setUsername(username);
            dataSource.setPassword(password);
            return dataSource;
        }

        public String username() {
            return username;
        }

        public String password() {
            return password;
        }

        private static String setting(String environmentName, String propertyName) {
            String value = System.getenv(environmentName);
            return value == null ? System.getProperty(propertyName) : value;
        }

        private static String requiredSetting(String environmentName, String propertyName) {
            String value = setting(environmentName, propertyName);
            if (value == null || value.isBlank()) {
                throw new IllegalStateException(environmentName + " must be configured when "
                        + "BRAINID_TEST_DATABASE_URL is set");
            }
            return value;
        }
    }
}
