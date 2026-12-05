package cn.tolim.brainid.communal.data.syncclient;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

@Repository
public class JdbcScimSyncLogRepository implements ScimSyncLogRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private final JdbcTemplate jdbcTemplate;

    public JdbcScimSyncLogRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(ScimSyncLog log) {
        jdbcTemplate.update("""
                insert into brainid_scim_sync_log
                    (id, instid, connectionid, resource, status, created, updated,
                     skipped, failed, message, createddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                ID_GENERATOR.generate(),
                log.instId(),
                log.connectionId(),
                log.resource().name(),
                log.status(),
                log.created(),
                log.updated(),
                log.skipped(),
                log.failed(),
                log.message(),
                Timestamp.from(log.createdDate()));
    }

    @Override
    public List<ScimSyncLog> page(String instId, String connectionId, int offset, int limit) {
        return jdbcTemplate.query(
                "select id, instid, connectionid, resource, status, created, updated,"
                        + " skipped, failed, message, createddate"
                        + " from brainid_scim_sync_log"
                        + " where instid = ? and connectionid = ?"
                        + " order by createddate desc, id desc limit ? offset ?",
                JdbcScimSyncLogRepository::mapRow,
                instId,
                connectionId,
                limit,
                offset);
    }

    @Override
    public long count(String instId, String connectionId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_scim_sync_log"
                        + " where instid = ? and connectionid = ?",
                Long.class,
                instId,
                connectionId);
        return count == null ? 0L : count;
    }

    private static ScimSyncLog mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new ScimSyncLog(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("connectionid"),
                ScimResourceType.valueOf(resultSet.getString("resource")),
                resultSet.getString("status"),
                resultSet.getInt("created"),
                resultSet.getInt("updated"),
                resultSet.getInt("skipped"),
                resultSet.getInt("failed"),
                resultSet.getString("message"),
                createdDate == null ? null : createdDate.toInstant());
    }
}