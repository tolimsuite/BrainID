package cn.tolim.brainid.communal.data.support;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.Connection;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("database")
@Tag("integration")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PostgresMigrationIntegrationTest {

    private static final String OLD_TABLE = "brainid_apps_extendapi_details";
    private static final String NEW_TABLE = "brainid_apps_extended_api_details";
    private static final String OLD_NETEASE =
            "cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiNeteaseQiyeMailAdapter";
    private static final String NEW_NETEASE =
            "cn.tolim.brainid.communal.protocol.extend.adapter.NeteaseQiyeMailAdapter";
    private final String schema = "brainid_migration_" + ProcessHandle.current().pid()
            + "_" + ThreadLocalRandom.current().nextInt(100_000);
    private JdbcTemplate jdbcTemplate;

    @BeforeAll
    void migrateToVersionOneAndSeedLegacyRows() throws Exception {
        PostgresTestEnvironment.database();
        PostgresTestEnvironment.Migration migration = PostgresTestEnvironment.migrate(
                schema, MigrationVersion.fromVersion("1"), "classpath:db/migration");
        assertThat(migration.version()).isEqualTo("1");
        jdbcTemplate = new JdbcTemplate(
                PostgresTestEnvironment.database().dataSource(schema));
        jdbcTemplate.execute("create table " + OLD_TABLE + " (id varchar(45) primary key)");
        jdbcTemplate.update("insert into " + OLD_TABLE + " (id) values ('legacy-extended')");
        jdbcTemplate.update("""
                insert into brainid_socials_provider (id, provider, providername, instid)
                values ('social-provider', 'MaxKey', 'Legacy Social', 'inst-migration')
                """);
        jdbcTemplate.update("""
                insert into brainid_socials_associate
                    (id, userid, username, provider, socialuserid, instid)
                values ('social-associate', 'user-1', 'legacy-user', 'MaxKey',
                        'social-1', 'inst-migration')
                """);
        jdbcTemplate.update("""
                insert into brainid_apps
                    (id, appname, loginurl, protocol, adapter, status, visible, issignature,
                     isextendattr, isadapter, sortindex, instid)
                values ('legacy-app', 'Legacy App', 'https://legacy.test', 'Extend_API', ?,
                        1, 1, 0, 0, 1, 0, 'inst-migration')
                """, OLD_NETEASE);
        jdbcTemplate.update("""
                insert into brainid_apps_adapters (id, name, adapter)
                values ('legacy-adapter', 'Legacy Adapter', ?)
                """, OLD_NETEASE);
        jdbcTemplate.update("""
                insert into brainid_groups (id, groupname, status, instid)
                values ('duplicate-group', 'First Duplicate', 1, 'inst-migration'),
                       ('duplicate-group', 'Second Duplicate', 1, 'inst-migration')
                """);
        jdbcTemplate.update("""
                insert into brainid_permission
                    (id, appid, groupid, resourceid, status, instid)
                values ('duplicate-permission-1', 'legacy-app', 'duplicate-group',
                        'legacy-resource', 1, 'inst-migration'),
                       ('duplicate-permission-2', 'legacy-app', 'duplicate-group',
                        'legacy-resource', 1, 'inst-migration')
                """);
    }

    @AfterAll
    void dropSchema() {
        jdbcTemplate.execute("drop schema if exists " + schema + " cascade");
    }

    @Test
    void migratesV1ToV2ToV3ToV4ToV5AndRemainsIdempotent() throws Exception {
        PostgresTestEnvironment.Migration versionTwo = PostgresTestEnvironment.migrate(
                schema, MigrationVersion.fromVersion("2"), "classpath:db/migration");
        assertThat(versionTwo.version()).isEqualTo("2");
        assertThat(jdbcTemplate.queryForObject(
                "select provider from brainid_socials_provider where id = 'social-provider'",
                String.class)).isEqualTo("brainid");
        assertThat(jdbcTemplate.queryForObject(
                "select provider from brainid_socials_associate where id = 'social-associate'",
                String.class)).isEqualTo("brainid");

        PostgresTestEnvironment.Migration latest = PostgresTestEnvironment.migrate(
                schema, MigrationVersion.LATEST, "classpath:db/migration");
        assertThat(latest.version()).isEqualTo("6");
        assertThat(tableExists(NEW_TABLE)).isTrue();
        assertThat(tableExists(OLD_TABLE)).isFalse();
        assertThat(jdbcTemplate.queryForObject(
                "select protocol from brainid_apps where id = 'legacy-app'", String.class))
                .isEqualTo("Extended_API");
        assertThat(jdbcTemplate.queryForObject(
                "select adapter from brainid_apps where id = 'legacy-app'", String.class))
                .isEqualTo(NEW_NETEASE);
        assertThat(jdbcTemplate.queryForObject(
                "select adapter from brainid_apps_adapters where id = 'legacy-adapter'",
                String.class)).isEqualTo(NEW_NETEASE);

        runSqlFileTwice("db/migration/V3__rename_extended_api_adapters.sql");
        Flyway flyway = PostgresTestEnvironment.flyway(schema, "classpath:db/migration");
        flyway.validate();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from brainid_apps where id = 'legacy-app'", Integer.class))
                .isEqualTo(1);
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("6");
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from pg_constraint
                where conrelid = 'brainid_groups'::regclass and contype = 'p'
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from brainid_groups where id = 'duplicate-group'
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from brainid_permission
                where appid = 'legacy-app' and groupid = 'duplicate-group'
                  and resourceid = 'legacy-resource' and status = 1
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from pg_indexes
                where schemaname = current_schema()
                  and indexname = 'uk_brainid_permission_active_subject'
                """, Integer.class)).isEqualTo(1);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into brainid_groups (id, groupname, status, instid)
                values ('duplicate-group', 'Third Duplicate', 1, 'inst-migration')
                """)).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into brainid_permission
                    (id, appid, groupid, resourceid, status, instid)
                values ('duplicate-permission-3', 'legacy-app', 'duplicate-group',
                        'legacy-resource', 1, 'inst-migration')
                """)).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    private boolean tableExists(String table) {
        Integer count = jdbcTemplate.queryForObject("""
                select count(*) from information_schema.tables
                where table_schema = current_schema() and table_name = ?
                """, Integer.class, table);
        return count != null && count == 1;
    }

    private void runSqlFileTwice(String location) throws Exception {
        ClassPathResource resource = new ClassPathResource(location);
        for (int i = 0; i < 2; i++) {
            try (Connection connection = jdbcTemplate.getDataSource().getConnection()) {
                ScriptUtils.executeSqlScript(connection, resource);
            }
        }
    }
}
