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
public class JdbcSyncCheckpointRepository implements SyncCheckpointRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS =
            "id, instid, syncid, resource, lastvalue, updatedate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcSyncCheckpointRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<SyncCheckpoint> list(String instId, String syncId) {
        return jdbcTemplate.query(
                "select " + COLUMNS
                        + " from brainid_sync_checkpoints where instid = ? and syncid = ?"
                        + " order by resource",
                JdbcSyncCheckpointRepository::mapRow,
                instId,
                syncId);
    }

    @Override
    public SyncCheckpoint find(String instId, String syncId, SyncCheckpointResource resource) {
        List<SyncCheckpoint> rows = jdbcTemplate.query(
                "select " + COLUMNS
                        + " from brainid_sync_checkpoints"
                        + " where instid = ? and syncid = ? and resource = ?",
                JdbcSyncCheckpointRepository::mapRow,
                instId,
                syncId,
                resource.name());
        return rows.isEmpty() ? null : rows.getFirst();
    }

    @Override
    public void save(String instId, String syncId, SyncCheckpointResource resource,
                     String lastValue, Instant updatedAt) {
        Timestamp updated = Timestamp.from(updatedAt);
        if (update(instId, syncId, resource, lastValue, updated) > 0) {
            return;
        }
        try {
            jdbcTemplate.update("""
                    insert into brainid_sync_checkpoints
                        (id, instid, syncid, resource, lastvalue, updatedate)
                    values (?, ?, ?, ?, ?, ?)
                    """,
                    ID_GENERATOR.generate(), instId, syncId, resource.name(), lastValue, updated);
        } catch (DuplicateKeyException exception) {
            // a concurrent run created the row first, so the update path owns the value
            if (update(instId, syncId, resource, lastValue, updated) == 0) {
                throw exception;
            }
        }
    }

    @Override
    public boolean delete(String instId, String syncId, SyncCheckpointResource resource) {
        return jdbcTemplate.update(
                "delete from brainid_sync_checkpoints"
                        + " where instid = ? and syncid = ? and resource = ?",
                instId, syncId, resource.name()) > 0;
    }

    private int update(String instId, String syncId, SyncCheckpointResource resource,
                       String lastValue, Timestamp updatedAt) {
        return jdbcTemplate.update(
                "update brainid_sync_checkpoints set lastvalue = ?, updatedate = ?"
                        + " where instid = ? and syncid = ? and resource = ?",
                lastValue, updatedAt, instId, syncId, resource.name());
    }

    private static SyncCheckpoint mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp updateDate = resultSet.getTimestamp("updatedate");
        return new SyncCheckpoint(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("syncid"),
                SyncCheckpointResource.valueOf(resultSet.getString("resource")),
                resultSet.getString("lastvalue"),
                updateDate == null ? null : updateDate.toInstant());
    }
}