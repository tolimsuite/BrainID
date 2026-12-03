package cn.tolim.brainid.communal.data.support;

import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;
import cn.tolim.brainid.communal.data.jpa.support.JpaRowMapper;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIf("cn.tolim.brainid.communal.data.support.PostgresTestEnvironment#externalDatabaseConfigured")
@Tag("database")
@Tag("integration")
@SpringJUnitConfig(PostgresTestConfiguration.class)
class PostgresTypeMappingIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void createProbeTable() {
        jdbcTemplate.execute("drop table if exists brainid_it_type_probe");
        jdbcTemplate.execute("""
                create table brainid_it_type_probe
                (
                    id         varchar(45) not null primary key,
                    active     boolean     not null,
                    happenedat timestamp   not null,
                    payload    bytea
                )
                """);
    }

    @AfterEach
    void dropProbeTable() {
        jdbcTemplate.execute("drop table if exists brainid_it_type_probe");
    }

    @Test
    void mapsPostgresBooleanTimestampAndByteaColumns() {
        Instant instant = Instant.parse("2025-06-07T08:09:10.123Z");
        jdbcTemplate.update(
                "insert into brainid_it_type_probe (id, active, happenedat, payload) values (?, ?, ?, ?)",
                "probe-1", true, Timestamp.from(instant), new byte[]{9, 8, 7});

        List<TypeProbe> rows = jdbcTemplate.query(
                "select * from brainid_it_type_probe", new JpaRowMapper<>(TypeProbe.class));

        assertThat(rows).singleElement().satisfies(probe -> {
            assertThat(probe.getId()).isEqualTo("probe-1");
            assertThat(probe.isActive()).isTrue();
            assertThat(probe.getHappenedAt().toInstant()).isEqualTo(instant);
            assertThat(probe.getPayload()).containsExactly(9, 8, 7);
        });
    }

    @Entity
    @Table(name = "brainid_it_type_probe")
    public static class TypeProbe extends JpaEntity {

        @Id
        @Column
        private String id;
        @Column
        private boolean active;
        @Column
        private java.util.Date happenedAt;
        @Column
        private byte[] payload;

        public String getId() {
            return id;
        }

        public boolean isActive() {
            return active;
        }

        public java.util.Date getHappenedAt() {
            return happenedAt;
        }

        public byte[] getPayload() {
            return payload;
        }
    }
}
