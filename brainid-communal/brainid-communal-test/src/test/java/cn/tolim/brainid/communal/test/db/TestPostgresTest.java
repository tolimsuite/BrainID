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
                try (ResultSet tenants = statement.executeQuery("select count(*) from brainid_tenants")) {
                    assertThat(tenants.next()).isTrue();
                    assertThat(tenants.getLong(1)).isZero();
                }
                try (ResultSet auditEvents = statement.executeQuery("select to_regclass('brainid_audit_events')")) {
                    assertThat(auditEvents.next()).isTrue();
                    assertThat(auditEvents.getString(1)).isEqualTo("brainid_audit_events");
                }
            }
        }
    }
}