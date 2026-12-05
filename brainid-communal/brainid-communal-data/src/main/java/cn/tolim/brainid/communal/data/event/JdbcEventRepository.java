package cn.tolim.brainid.communal.data.event;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Repository
public class JdbcEventRepository implements EventRepository {

    private static final String COLUMNS =
            "id, seq, instid, orgid, actorid, actorname, eventtype, aggregate, aggregateid, "
                    + "payload, previoushash, hash, occurreddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcEventRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public long nextSeq() {
        Long seq = jdbcTemplate.queryForObject(
                "select nextval(pg_get_serial_sequence('brainid_event', 'seq'))", Long.class);
        if (seq == null) {
            throw new IllegalStateException("brainid_event seq sequence is not available");
        }
        return seq;
    }

    @Override
    public void lockChain(String instId) {
        jdbcTemplate.query("select pg_advisory_xact_lock(hashtext(?))",
                resultSet -> null, instId);
    }

    @Override
    public String latestHash(String instId) {
        List<String> hashes = jdbcTemplate.query(
                "select hash from brainid_event where instid = ? order by seq desc limit 1",
                (resultSet, rowNumber) -> resultSet.getString("hash"),
                instId);
        return hashes.isEmpty() ? null : hashes.getFirst();
    }

    @Override
    public void insert(EventRecord event) {
        if (event.seq() == null) {
            throw new IllegalArgumentException(
                    "An appended event must carry its reserved seq: " + event.id());
        }
        jdbcTemplate.update("""
                insert into brainid_event
                    (id, seq, instid, orgid, actorid, actorname, eventtype, aggregate, aggregateid,
                     payload, previoushash, hash, occurreddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                event.id(),
                event.seq(),
                event.instId(),
                event.orgId(),
                event.actorId(),
                event.actorName(),
                event.eventType(),
                event.aggregate(),
                event.aggregateId(),
                event.payload(),
                event.previousHash(),
                event.hash(),
                Timestamp.from(event.occurredDate()));
    }

    @Override
    public EventRecord findById(String instId, String id) {
        List<EventRecord> events = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_event where instid = ? and id = ?",
                JdbcEventRepository::mapRow,
                instId,
                id);
        return events.isEmpty() ? null : events.getFirst();
    }

    @Override
    public List<EventRecord> range(String instId, String eventType, Instant from, Instant to,
                                   int limit) {
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        String sql = "select " + COLUMNS + " from brainid_event"
                + where(eventType, null, from, to, arguments)
                + " order by seq limit ?";
        arguments.add(limit);
        return jdbcTemplate.query(sql, JdbcEventRepository::mapRow, arguments.toArray());
    }

    @Override
    public List<EventRecord> page(String instId, String eventType, String aggregate, Instant from,
                                  Instant to, int limit, int offset) {
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        String sql = "select " + COLUMNS + " from brainid_event"
                + where(eventType, aggregate, from, to, arguments)
                + " order by seq desc limit ? offset ?";
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql, JdbcEventRepository::mapRow, arguments.toArray());
    }

    @Override
    public long count(String instId, String eventType, String aggregate, Instant from, Instant to) {
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        String sql = "select count(*) from brainid_event"
                + where(eventType, aggregate, from, to, arguments);
        Long total = jdbcTemplate.queryForObject(sql, Long.class, arguments.toArray());
        return total == null ? 0L : total;
    }

    @Override
    public List<EventRecord> chain(String instId) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_event where instid = ? order by seq",
                JdbcEventRepository::mapRow,
                instId);
    }

    private static String where(String eventType, String aggregate, Instant from, Instant to,
                                List<Object> arguments) {
        StringBuilder sql = new StringBuilder(" where instid = ?");
        if (eventType != null && !eventType.isBlank()) {
            sql.append(" and eventtype = ?");
            arguments.add(eventType);
        }
        if (aggregate != null && !aggregate.isBlank()) {
            sql.append(" and aggregate = ?");
            arguments.add(aggregate);
        }
        if (from != null) {
            sql.append(" and occurreddate >= ?");
            arguments.add(Timestamp.from(from));
        }
        if (to != null) {
            sql.append(" and occurreddate <= ?");
            arguments.add(Timestamp.from(to));
        }
        return sql.toString();
    }

    // occurreddate carries no zone, so every node that appends and verifies must share one zone.
    private static EventRecord mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new EventRecord(
                resultSet.getString("id"),
                resultSet.getLong("seq"),
                resultSet.getString("instid"),
                resultSet.getString("orgid"),
                resultSet.getString("actorid"),
                resultSet.getString("actorname"),
                resultSet.getString("eventtype"),
                resultSet.getString("aggregate"),
                resultSet.getString("aggregateid"),
                resultSet.getString("payload"),
                resultSet.getString("previoushash"),
                resultSet.getString("hash"),
                resultSet.getTimestamp("occurreddate").toInstant());
    }
}