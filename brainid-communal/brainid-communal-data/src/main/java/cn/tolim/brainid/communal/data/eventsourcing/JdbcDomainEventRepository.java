package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.ConflictException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

@Repository("domainEventRepository")
public class JdbcDomainEventRepository implements DomainEventRepository {

    private static final String COLUMNS =
            "id, seq, instid, aggregate_type, aggregate_id, aggregate_version, event_type, "
                    + "payload, metadata, actorid, actorname, occurreddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcDomainEventRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public long currentVersion(String aggregateType, String aggregateId) {
        // FOR UPDATE serializes writers per aggregate; the unique version index still decides races.
        List<Long> versions = jdbcTemplate.query(
                "select aggregate_version from brainid_domain_event"
                        + " where aggregate_type = ? and aggregate_id = ?"
                        + " order by aggregate_version desc limit 1 for update",
                (resultSet, rowNumber) -> resultSet.getLong("aggregate_version"),
                aggregateType,
                aggregateId);
        return versions.isEmpty() ? 0L : versions.getFirst();
    }

    @Override
    public List<DomainEvent> load(String aggregateType, String aggregateId) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_domain_event"
                        + " where aggregate_type = ? and aggregate_id = ?"
                        + " order by aggregate_version",
                JdbcDomainEventRepository::mapRow,
                aggregateType,
                aggregateId);
    }

    @Override
    public List<DomainEvent> readAfter(String instId, long afterSeq, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_domain_event"
                        + " where instid = ? and seq > ? order by seq limit ?",
                JdbcDomainEventRepository::mapRow,
                instId,
                afterSeq,
                limit);
    }

    @Override
    public List<DomainEvent> readAggregate(String aggregateType, String aggregateId,
                                           long afterVersion) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_domain_event"
                        + " where aggregate_type = ? and aggregate_id = ? and aggregate_version > ?"
                        + " order by aggregate_version",
                JdbcDomainEventRepository::mapRow,
                aggregateType,
                aggregateId,
                afterVersion);
    }

    @Override
    public long maxSeq(String instId) {
        return jdbcTemplate.queryForObject(
                "select coalesce(max(seq), 0) from brainid_domain_event where instid = ?",
                Long.class,
                instId);
    }

    @Override
    public long insert(DomainEvent event) {
        try {
            Long seq = jdbcTemplate.queryForObject("""
                    insert into brainid_domain_event
                        (id, instid, aggregate_type, aggregate_id, aggregate_version, event_type,
                         payload, metadata, actorid, actorname, occurreddate)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    returning seq
                    """,
                    Long.class,
                    event.id(),
                    event.instId(),
                    event.aggregateType(),
                    event.aggregateId(),
                    event.aggregateVersion(),
                    event.eventType(),
                    event.payloadJson(),
                    event.metadataJson(),
                    event.actorId(),
                    event.actorName(),
                    Timestamp.from(event.occurredDate()));
            if (seq == null) {
                throw new IllegalStateException("Event insert returned no seq for " + event.id());
            }
            return seq;
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("EVENT_VERSION_CONFLICT",
                    "Aggregate " + event.aggregateType() + '/' + event.aggregateId()
                            + " already has version " + event.aggregateVersion(), exception);
        }
    }

    @Override
    public List<DomainEvent> page(String instId, String aggregateType, String aggregateId,
                                  String eventType, int limit, long offset) {
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        String sql = "select " + COLUMNS + " from brainid_domain_event"
                + where(aggregateType, aggregateId, eventType, arguments)
                + " order by seq desc limit ? offset ?";
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql, JdbcDomainEventRepository::mapRow, arguments.toArray());
    }

    @Override
    public long count(String instId, String aggregateType, String aggregateId, String eventType) {
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        String sql = "select count(*) from brainid_domain_event"
                + where(aggregateType, aggregateId, eventType, arguments);
        return jdbcTemplate.queryForObject(sql, Long.class, arguments.toArray());
    }

    private static String where(String aggregateType, String aggregateId, String eventType,
                                List<Object> arguments) {
        StringBuilder sql = new StringBuilder(" where instid = ?");
        if (aggregateType != null && !aggregateType.isBlank()) {
            sql.append(" and aggregate_type = ?");
            arguments.add(aggregateType);
        }
        if (aggregateId != null && !aggregateId.isBlank()) {
            sql.append(" and aggregate_id = ?");
            arguments.add(aggregateId);
        }
        if (eventType != null && !eventType.isBlank()) {
            sql.append(" and event_type = ?");
            arguments.add(eventType);
        }
        return sql.toString();
    }

    private static DomainEvent mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new DomainEvent(
                resultSet.getString("id"),
                resultSet.getLong("seq"),
                resultSet.getString("instid"),
                resultSet.getString("aggregate_type"),
                resultSet.getString("aggregate_id"),
                resultSet.getLong("aggregate_version"),
                resultSet.getString("event_type"),
                resultSet.getString("payload"),
                resultSet.getString("metadata"),
                resultSet.getString("actorid"),
                resultSet.getString("actorname"),
                resultSet.getTimestamp("occurreddate").toInstant());
    }
}