package cn.tolim.brainid.communal.test.db;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.DirectoryResourceAccessor;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

public final class TestPostgres implements AutoCloseable {

    private final PostgreSQLContainer container;

    public TestPostgres() {
        container = new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));
        container.start();
    }

    public String jdbcUrl() {
        return container.getJdbcUrl();
    }

    public String username() {
        return container.getUsername();
    }

    public String password() {
        return container.getPassword();
    }

    public void migrate(Path dbDirectory) throws Exception {
        try (Connection connection = DriverManager.getConnection(jdbcUrl(), username(), password());
             DirectoryResourceAccessor accessor = new DirectoryResourceAccessor(dbDirectory)) {
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            try (Liquibase liquibase = new Liquibase("changelog.yaml", accessor, database)) {
                liquibase.update(new Contexts(), new LabelExpression());
            }
        }
    }

    @Override
    public void close() {
        container.stop();
    }
}