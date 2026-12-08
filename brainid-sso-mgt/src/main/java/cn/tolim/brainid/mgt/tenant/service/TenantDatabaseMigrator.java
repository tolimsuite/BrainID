package cn.tolim.brainid.mgt.tenant.service;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.exception.DatabaseException;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TenantDatabaseMigrator {

    private static final Logger log = LoggerFactory.getLogger(TenantDatabaseMigrator.class);

    private static final String CHANGELOG = "db/changelog.yaml";

    public String migrate(String jdbcUrl, String username, String password) {
        ClassLoaderResourceAccessor accessor = new ClassLoaderResourceAccessor();
        Database database = null;
        try {
            database = DatabaseFactory.getInstance()
                    .openDatabase(jdbcUrl, username, password, null, null, null, null, accessor);
            Liquibase liquibase = new Liquibase(CHANGELOG, accessor, database);
            liquibase.update(new Contexts(), new LabelExpression());
        } catch (LiquibaseException e) {
            log.warn("tenant database migration failed", e);
            throw new IllegalStateException("tenant database migration failed", e);
        } finally {
            if (database != null) {
                try {
                    database.close();
                } catch (DatabaseException ignored) {
                    // the migration result has already been captured
                }
            }
        }
        return latestChangeSet(jdbcUrl, username, password);
    }

    private static String latestChangeSet(String jdbcUrl, String username, String password) {
        try (Connection connection = DriverManager.getConnection(jdbcUrl, username, password);
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT id FROM databasechangelog ORDER BY orderexecuted DESC NULLS LAST LIMIT 1")) {
            return result.next() ? result.getString(1) : "unknown";
        } catch (SQLException e) {
            throw new IllegalStateException("cannot read the tenant changelog version", e);
        }
    }
}