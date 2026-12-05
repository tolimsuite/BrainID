package cn.tolim.brainid.communal.data.eventsourcing;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcAggregateSnapshotRepository implements AggregateSnapshotRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcAggregateSnapshotRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<AggregateSnapshot> find(String aggregateType, String aggregateId) {
        List<AggregateSnapshot> rows = jdbcTemplate.query(
                "select aggregate_type, aggregate_id, version, state, updatedate"
                        + " from brainid_aggregate_snapshot"
                        + " where aggregate_type = ? and aggregate_id = ?",
                JdbcAggregateSnapshotRepository::mapRow,
                aggregateType,
                aggregateId);
        return rows.stream().findFirst();
    }

    @Override
    public void save(String aggregateType, String aggregateId, long version, String stateJson) {
        jdbcTemplate.update("""
                insert into brainid_aggregate_snapshot
                    (aggregate_type, aggregate_id, version, state, updatedate)
                values (?, ?, ?, ?, CURRENT_TIMESTAMP)
                on conflict (aggregate_type, aggregate_id) do update
                    set version = excluded.version,
                        state = excluded.state,
                        updatedate = CURRENT_TIMESTAMP
                """,
                aggregateType,
                aggregateId,
                version,
                stateJson);
    }

    private static AggregateSnapshot mapRow(ResultSet resultSet, int rowNumber)
            throws SQLException {
        Timestamp updateDate = resultSet.getTimestamp("updatedate");
        return new AggregateSnapshot(
                resultSet.getString("aggregate_type"),
                resultSet.getString("aggregate_id"),
                resultSet.getLong("version"),
                resultSet.getString("state"),
                updateDate == null ? null : updateDate.toInstant());
    }
}