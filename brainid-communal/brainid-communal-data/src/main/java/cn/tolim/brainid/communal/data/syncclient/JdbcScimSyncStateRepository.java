package cn.tolim.brainid.communal.data.syncclient;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcScimSyncStateRepository implements ScimSyncStateRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private final JdbcTemplate jdbcTemplate;

    public JdbcScimSyncStateRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public ScimSyncState find(String instId, String connectionId, ScimResourceType resource) {
        List<ScimSyncState> rows = jdbcTemplate.query(
                "select id, instid, connectionid, resource, lastvalue, updatedate"
                        + " from brainid_scim_sync_state"
                        + " where instid = ? and connectionid = ? and resource = ?",
                JdbcScimSyncStateRepository::mapRow,
                instId,
                connectionId,
                resource.name());
        return rows.isEmpty() ? null : rows.getFirst();
    }

    @Override
    public void save(String instId, String connectionId, ScimResourceType resource,
                     String lastValue, Instant updatedAt) {
        Timestamp updated = Timestamp.from(updatedAt);
        if (update(instId, connectionId, resource, lastValue, updated) > 0) {
            return;
        }
        try {
            jdbcTemplate.update("""
                    insert into brainid_scim_sync_state
                        (id, instid, connectionid, resource, lastvalue, updatedate)
                    values (?, ?, ?, ?, ?, ?)
                    """,
                    ID_GENERATOR.generate(), instId, connectionId, resource.name(),
                    lastValue, updated);
        } catch (DuplicateKeyException exception) {
            // a concurrent run created the row first, so the update path owns the value
            if (update(instId, connectionId, resource, lastValue, updated) == 0) {
                throw exception;
            }
        }
    }

    private int update(String instId, String connectionId, ScimResourceType resource,
                       String lastValue, Timestamp updatedAt) {
        return jdbcTemplate.update(
                "update brainid_scim_sync_state set lastvalue = ?, updatedate = ?"
                        + " where instid = ? and connectionid = ? and resource = ?",
                lastValue, updatedAt, instId, connectionId, resource.name());
    }

    private static ScimSyncState mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp updateDate = resultSet.getTimestamp("updatedate");
        return new ScimSyncState(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("connectionid"),
                ScimResourceType.valueOf(resultSet.getString("resource")),
                resultSet.getString("lastvalue"),
                updateDate == null ? null : updateDate.toInstant());
    }
}