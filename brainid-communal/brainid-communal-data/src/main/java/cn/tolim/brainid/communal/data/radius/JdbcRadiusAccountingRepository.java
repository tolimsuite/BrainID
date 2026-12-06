package cn.tolim.brainid.communal.data.radius;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;

public final class JdbcRadiusAccountingRepository implements RadiusAccountingRepository {

    private static final String INSERT_SQL = """
            insert into brainid_radius_accounting (id, instid, sessionid, username, nasip,
                nasport, status, inputoctets, outputoctets, sessiontime, eventtime, createddate)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, current_timestamp)
            """;

    private final JdbcTemplate jdbcTemplate;
    private final String instId;

    public JdbcRadiusAccountingRepository(JdbcTemplate jdbcTemplate, String instId) {
        this.jdbcTemplate = jdbcTemplate;
        this.instId = instId;
    }

    @Override
    public void save(RadiusAccountingEvent event) {
        jdbcTemplate.update(INSERT_SQL,
                new IdGeneratorFactory().generate(),
                instId,
                event.sessionId(),
                event.username(),
                event.nasIp(),
                event.nasPort(),
                event.status(),
                event.inputOctets(),
                event.outputOctets(),
                event.sessionTime(),
                Timestamp.from(event.eventTime()));
    }
}