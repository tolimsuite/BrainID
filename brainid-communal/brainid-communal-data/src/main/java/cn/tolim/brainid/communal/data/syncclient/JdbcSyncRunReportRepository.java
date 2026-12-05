package cn.tolim.brainid.communal.data.syncclient;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;

@Repository
public class JdbcSyncRunReportRepository implements SyncRunReportRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final int OBJECT_NAME_MAX_LENGTH = 45;

    private final JdbcTemplate jdbcTemplate;

    public JdbcSyncRunReportRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public long countUsers(String instId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_userinfo where instid = ?", Long.class, instId);
        return count == null ? 0L : count;
    }

    @Override
    public long countGroups(String instId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_groups where instid = ?", Long.class, instId);
        return count == null ? 0L : count;
    }

    @Override
    public long countProcessedObjects(String instId, String syncId, Instant since) {
        Long count = jdbcTemplate.queryForObject("""
                select count(*)
                  from brainid_history_synchronizer
                 where instid = ?
                   and syncid = ?
                   and synctime >= ?
                """, Long.class, instId, syncId, Timestamp.from(since));
        return count == null ? 0L : count;
    }

    @Override
    public void recordMigrationSummary(String instId, String syncId, String syncName,
                                       int created, int updated, int skipped, int failed,
                                       Instant recordedAt) {
        jdbcTemplate.update("""
                insert into brainid_history_synchronizer
                    (id, syncid, syncname, objectid, objectname, objecttype,
                     synctime, result, instid, detail)
                values (?, ?, ?, ?, ?, 'Synchronizer', ?, 'migration', ?, ?)
                """,
                ID_GENERATOR.generate(),
                syncId,
                truncate(syncName),
                syncId,
                "migration",
                Timestamp.from(recordedAt),
                instId,
                summary(created, updated, skipped, failed));
    }

    private static String summary(int created, int updated, int skipped, int failed) {
        return "{\"created\":" + created
                + ",\"updated\":" + updated
                + ",\"skipped\":" + skipped
                + ",\"failed\":" + failed + "}";
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= OBJECT_NAME_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, OBJECT_NAME_MAX_LENGTH);
    }
}