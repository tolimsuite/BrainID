package cn.tolim.brainid.communal.test.db;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import org.junit.jupiter.api.Test;

class TestPostgresTest {

    @Test
    void migratesChangelogIntoEmptyDatabase() throws Exception {
        try (TestPostgres postgres = new TestPostgres()) {
            postgres.migrate(Path.of(System.getProperty("brainid.db.dir")));

            try (Connection connection = DriverManager.getConnection(
                    postgres.jdbcUrl(), postgres.username(), postgres.password());
                 Statement statement = connection.createStatement()) {
                try (ResultSet tenants = statement.executeQuery("select to_regclass('brainid_tenants')")) {
                    assertThat(tenants.next()).isTrue();
                    assertThat(tenants.getString(1)).isNull();
                }
                try (ResultSet organizations =
                             statement.executeQuery("select to_regclass('brainid_organizations')")) {
                    assertThat(organizations.next()).isTrue();
                    assertThat(organizations.getString(1)).isEqualTo("brainid_organizations");
                }
                try (ResultSet auditEvents = statement.executeQuery("select to_regclass('brainid_audit_events')")) {
                    assertThat(auditEvents.next()).isTrue();
                    assertThat(auditEvents.getString(1)).isEqualTo("brainid_audit_events");
                }
            }
        }
    }
}