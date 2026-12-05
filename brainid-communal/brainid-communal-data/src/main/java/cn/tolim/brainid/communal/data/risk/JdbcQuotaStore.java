package cn.tolim.brainid.communal.data.risk;

import cn.tolim.brainid.communal.core.error.ConflictException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcQuotaStore implements QuotaStore {

    private static final String COLUMNS =
            "id, instid, quota_key, maxvalue, status, createdby, createddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcQuotaStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<Quota> findEnabled(String instId, String quotaKey) {
        List<Quota> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_quotas"
                        + " where instid = ? and quota_key = ? and status = 1",
                JdbcQuotaStore::mapRow,
                instId,
                quotaKey);
        return rows.stream().findFirst();
    }

    @Override
    public List<Quota> page(String instId, int offset, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_quotas"
                        + " where instid = ? order by createddate desc, id desc"
                        + " limit ? offset ?",
                JdbcQuotaStore::mapRow,
                instId,
                limit,
                offset);
    }

    @Override
    public long count(String instId) {
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from brainid_quotas where instid = ?",
                Long.class,
                instId);
        return total;
    }

    @Override
    public Optional<Quota> find(String id, String instId) {
        List<Quota> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_quotas where id = ? and instid = ?",
                JdbcQuotaStore::mapRow,
                id,
                instId);
        return rows.stream().findFirst();
    }

    @Override
    public boolean exists(String instId, String quotaKey, String excludeId) {
        Long total = jdbcTemplate.queryForObject("""
                select count(*) from brainid_quotas
                 where instid = ? and quota_key = ? and id <> ?
                """,
                Long.class,
                instId,
                quotaKey,
                excludeId == null ? "" : excludeId);
        return total != null && total > 0;
    }

    @Override
    public void insert(Quota quota) {
        try {
            jdbcTemplate.update("""
                    insert into brainid_quotas
                        (id, instid, quota_key, maxvalue, status, createdby)
                    values (?, ?, ?, ?, ?, ?)
                    """,
                    quota.id(),
                    quota.instId(),
                    quota.quotaKey(),
                    quota.maxValue(),
                    quota.status(),
                    quota.createdBy());
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("QUOTA_DUPLICATE",
                    "A quota already exists for key " + quota.quotaKey(), exception);
        }
    }

    @Override
    public boolean update(Quota quota) {
        try {
            return jdbcTemplate.update("""
                    update brainid_quotas
                       set quota_key = ?, maxvalue = ?, status = ?
                     where id = ? and instid = ?
                    """,
                    quota.quotaKey(),
                    quota.maxValue(),
                    quota.status(),
                    quota.id(),
                    quota.instId()) == 1;
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("QUOTA_DUPLICATE",
                    "A quota already exists for key " + quota.quotaKey(), exception);
        }
    }

    @Override
    public boolean delete(String id, String instId) {
        return jdbcTemplate.update(
                "delete from brainid_quotas where id = ? and instid = ?",
                id,
                instId) == 1;
    }

    private static Quota mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new Quota(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("quota_key"),
                resultSet.getLong("maxvalue"),
                resultSet.getInt("status"),
                resultSet.getString("createdby"),
                createdDate == null ? null : createdDate.toInstant());
    }
}