package cn.tolim.brainid.communal.data.siem;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcSiemEventReader implements SiemEventReader {

    private static final String COLUMNS =
            "id, instid, orgid, actorid, actorname, eventtype, aggregate, aggregateid, payload,"
                    + " occurreddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcSiemEventReader(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<SiemEvent> after(String instId, Instant lastCreatedDate, String lastEventId,
                                 int limit) {
        // A checkpoint stores both fields together, so a partial row restarts the stream instead of skipping events.
        if (lastCreatedDate == null || lastEventId == null) {
            return jdbcTemplate.query(
                    "select " + COLUMNS + " from brainid_event where instid = ?"
                            + " order by occurreddate, id limit ?",
                    JdbcSiemEventReader::mapRow,
                    instId,
                    limit);
        }
        Timestamp checkpoint = Timestamp.from(lastCreatedDate);
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_event where instid = ?"
                        + " and (occurreddate > ? or (occurreddate = ? and id > ?))"
                        + " order by occurreddate, id limit ?",
                JdbcSiemEventReader::mapRow,
                instId,
                checkpoint,
                checkpoint,
                lastEventId,
                limit);
    }

    private static SiemEvent mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new SiemEvent(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("orgid"),
                resultSet.getString("actorid"),
                resultSet.getString("actorname"),
                resultSet.getString("eventtype"),
                resultSet.getString("aggregate"),
                resultSet.getString("aggregateid"),
                resultSet.getString("payload"),
                resultSet.getTimestamp("occurreddate").toInstant());
    }
}