package cn.tolim.brainid.communal.data.siem;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcSiemCheckpointRepository implements SiemCheckpointRepository {

    private static final String COLUMNS = "id, instid, targetid, lasteventid, lastcreateddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcSiemCheckpointRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<SiemCheckpoint> find(String instId, String targetId) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_siem_checkpoints"
                        + " where instid = ? and targetid = ?",
                (resultSet, rowNumber) -> new SiemCheckpoint(
                        resultSet.getString("id"),
                        resultSet.getString("instid"),
                        resultSet.getString("targetid"),
                        resultSet.getString("lasteventid"),
                        createdDate(resultSet.getTimestamp("lastcreateddate"))),
                instId,
                targetId).stream().findFirst();
    }

    @Override
    public void advance(String instId, String targetId, String eventId, Instant occurredDate) {
        jdbcTemplate.update("""
                insert into brainid_siem_checkpoints
                    (id, instid, targetid, lasteventid, lastcreateddate)
                values (?, ?, ?, ?, ?)
                on conflict (instid, targetid) do update
                   set lasteventid = excluded.lasteventid,
                       lastcreateddate = excluded.lastcreateddate
                """,
                UUID.randomUUID().toString(),
                instId,
                targetId,
                eventId,
                Timestamp.from(occurredDate));
    }

    @Override
    public void deleteByTarget(String instId, String targetId) {
        jdbcTemplate.update(
                "delete from brainid_siem_checkpoints where instid = ? and targetid = ?",
                instId,
                targetId);
    }

    private static Instant createdDate(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}