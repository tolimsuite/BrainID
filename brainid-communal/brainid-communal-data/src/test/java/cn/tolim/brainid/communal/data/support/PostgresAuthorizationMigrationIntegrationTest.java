package cn.tolim.brainid.communal.data.support;

import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("database")
@Tag("integration")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PostgresAuthorizationMigrationIntegrationTest {

    private final String schema = "brainid_authz_migration_" + ProcessHandle.current().pid()
            + "_" + ThreadLocalRandom.current().nextInt(100_000);
    private JdbcTemplate jdbcTemplate;

    @BeforeAll
    void createLegacyAuthorizationSchema() {
        PostgresTestEnvironment.Migration migration = PostgresTestEnvironment.migrate(
                schema, MigrationVersion.fromVersion("5"), "classpath:db/migration");
        assertThat(migration.version()).isEqualTo("5");
        jdbcTemplate = new JdbcTemplate(
                PostgresTestEnvironment.database().dataSource(schema));
        jdbcTemplate.update("""
                insert into brainid_apps (id, appname, loginurl, status, instid)
                values ('legacy-app', 'Legacy App', 'https://legacy.test', 1, 'inst-migration')
                """);
        jdbcTemplate.update("""
                insert into brainid_resources
                    (id, resourcename, permission, status, appid, instid)
                values ('9007199254740993', 'Legacy Resource', '', '1',
                        'legacy-app', 'inst-migration')
                """);
        jdbcTemplate.update("""
                insert into brainid_resources
                    (id, resourcename, permission, status, appid, instid)
                values ('9007199254740994', 'Whitespace Resource', '   ', '1',
                        'legacy-app', 'inst-migration')
                """);
        jdbcTemplate.execute("""
                create table brainid_data_policy
                (
                    id                  varchar(50) not null,
                    instid              varchar(45) not null,
                    appid               varchar(45) not null,
                    dataset             varchar(100) not null,
                    scope               varchar(20) not null default 'ALL',
                    action              varchar(20) not null default '*',
                    subject_type        varchar(20) not null,
                    subject_id          varchar(45) not null,
                    effect              varchar(10) not null default 'ALLOW',
                    priority            integer not null default 100,
                    condition_json      jsonb,
                    row_filter_json     jsonb,
                    column_masks_json   jsonb,
                    status              smallint not null default 1,
                    createdby           varchar(45),
                    createddate         timestamp default current_timestamp,
                    modifiedby          varchar(45),
                    modifieddate        timestamp,
                    primary key (id),
                    constraint ck_brainid_data_policy_scope
                        check (scope in ('SELF', 'DEPT', 'DEPT_TREE', 'CUSTOM', 'ALL'))
                )
                """);
        jdbcTemplate.update("""
                insert into brainid_data_policy
                    (id, instid, appid, dataset, scope, action, subject_type, subject_id,
                     effect, priority, status)
                values ('legacy-policy', 'inst-migration', 'legacy-app', 'order', 'ALL',
                        '*', 'ALL', '*', 'ALLOW', 100, 1)
                """);
    }

    @AfterAll
    void dropSchema() {
        if (jdbcTemplate != null) {
            jdbcTemplate.execute("drop schema if exists " + schema + " cascade");
        }
    }

    @Test
    void upgradesLegacyScopeCheckAndInitializesAuthorizationVersionsIdempotently()
            throws IOException, SQLException {
        PostgresTestEnvironment.Migration latest = PostgresTestEnvironment.migrate(
                schema, MigrationVersion.LATEST, "classpath:db/migration");

        assertThat(latest.version()).isEqualTo("6");
        assertThat(jdbcTemplate.queryForObject("""
                select scope from brainid_data_policy where id = 'legacy-policy'
                """, String.class)).isEqualTo("ALL");

        assertThat(jdbcTemplate.update("""
                update brainid_data_policy set scope = 'NONE' where id = 'legacy-policy'
                """)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("""
                select scope from brainid_data_policy where id = 'legacy-policy'
                """, String.class)).isEqualTo("NONE");

        assertThat(jdbcTemplate.update("""
                insert into brainid_data_policy
                    (id, instid, appid, dataset, scope, action, subject_type, subject_id,
                     effect, priority, status)
                values ('none-policy', 'inst-migration', 'legacy-app', 'order', 'NONE',
                        '*', 'ALL', '*', 'ALLOW', 100, 1)
                """)).isEqualTo(1);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into brainid_data_policy
                    (id, instid, appid, dataset, scope, action, subject_type, subject_id,
                     effect, priority, status)
                values ('invalid-policy', 'inst-migration', 'legacy-app', 'order', 'INVALID',
                        '*', 'ALL', '*', 'ALLOW', 100, 1)
                """)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into brainid_data_policy
                    (id, instid, appid, dataset, scope, action, subject_type, subject_id,
                     effect, priority, status)
                values ('invalid-effect', 'inst-migration', 'legacy-app', 'order', 'ALL',
                        '*', 'ALL', '*', 'MAYBE', 100, 1)
                """)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into brainid_data_policy
                    (id, instid, appid, dataset, scope, action, subject_type, subject_id,
                     effect, priority, status)
                values ('invalid-subject', 'inst-migration', 'legacy-app', 'order', 'ALL',
                        '*', 'TEAM', '*', 'ALLOW', 100, 1)
                """)).isInstanceOf(DataIntegrityViolationException.class);

        String migratedPermission = jdbcTemplate.queryForObject("""
                select permission from brainid_resources where id = '9007199254740993'
                """, String.class);
        assertThat(migratedPermission).isEqualTo("legacy:9007199254740993");
        assertThat(migratedPermission).matches("^[a-z][a-z0-9_.:-]{1,199}$");
        assertThat(jdbcTemplate.queryForObject("""
                select permission from brainid_resources where id = '9007199254740994'
                """, String.class))
                .isEqualTo("legacy:9007199254740994")
                .matches("^[a-z][a-z0-9_.:-]{1,199}$");
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into brainid_resources
                    (id, resourcename, permission, status, appid, instid)
                values ('legacy-resource-duplicate', 'Duplicate', ?, '1',
                        'legacy-app', 'inst-migration')
                """, migratedPermission))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into brainid_resources
                    (id, resourcename, permission, status, appid, instid)
                values ('legacy-resource-null', 'Null Permission', null, '1',
                        'legacy-app', 'inst-migration')
                """)).isInstanceOf(DataIntegrityViolationException.class);

        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from brainid_authz_version
                where instid = 'inst-migration'
                  and ((scope = 'TENANT' and scopeid = 'inst-migration')
                    or (scope = 'APP' and scopeid = 'legacy-app'))
                """, Integer.class)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("""
                select version from brainid_authz_version
                where instid = 'inst-migration' and scope = 'TENANT'
                  and scopeid = 'inst-migration'
                """, Long.class)).isEqualTo(1L);
        assertThat(jdbcTemplate.queryForObject("""
                select version from brainid_authz_version
                where instid = 'inst-migration' and scope = 'APP'
                  and scopeid = 'legacy-app'
                """, Long.class)).isEqualTo(1L);

        jdbcTemplate.update("""
                update brainid_authz_version set version = 7
                where instid = 'inst-migration' and scope = 'APP'
                  and scopeid = 'legacy-app'
                """);
        runV6();
        runV6();

        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from brainid_authz_version
                where instid = 'inst-migration'
                """, Integer.class)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("""
                select version from brainid_authz_version
                where instid = 'inst-migration' and scope = 'APP'
                  and scopeid = 'legacy-app'
                """, Long.class)).isEqualTo(7L);
    }

    private void runV6() throws IOException, SQLException {
        ClassPathResource resource = new ClassPathResource("db/migration/V6__authorization_pdp.sql");
        String sql = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        try (Connection connection = jdbcTemplate.getDataSource().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
