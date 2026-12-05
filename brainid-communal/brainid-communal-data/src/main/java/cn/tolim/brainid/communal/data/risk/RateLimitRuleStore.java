package cn.tolim.brainid.communal.data.risk;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import cn.tolim.brainid.communal.core.error.ConflictException;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class RateLimitRuleStore {

    private static final String COLUMNS = "id, instid, name, scope, limitcount, windowseconds,"
            + " status, createdby, createddate";
    private static final String GLOBAL_INST_ID = "*";

    private final JdbcTemplate jdbcTemplate;

    public RateLimitRuleStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<RateLimitRule> findEnabled(RateLimitScope scope, String instId) {
        List<RateLimitRule> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_rate_limits"
                        + " where status = 1 and scope = ? and (instid = ? or instid = ?)"
                        + " order by (instid = ?) asc, createddate desc limit 1",
                RateLimitRuleStore::mapRow,
                scope.name(),
                scopeOrGlobal(instId),
                GLOBAL_INST_ID,
                GLOBAL_INST_ID);
        return rows.stream().findFirst();
    }

    public List<RateLimitRule> page(String instId, int offset, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_rate_limits"
                        + " where instid = ? order by createddate desc, id desc"
                        + " limit ? offset ?",
                RateLimitRuleStore::mapRow,
                instId,
                limit,
                offset);
    }

    public long count(String instId) {
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from brainid_rate_limits where instid = ?",
                Long.class,
                instId);
        return total;
    }

    public Optional<RateLimitRule> find(String id, String instId) {
        List<RateLimitRule> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_rate_limits where id = ? and instid = ?",
                RateLimitRuleStore::mapRow,
                id,
                instId);
        return rows.stream().findFirst();
    }

    public boolean existsEnabled(String instId, RateLimitScope scope, String excludeId) {
        Long total = jdbcTemplate.queryForObject("""
                select count(*) from brainid_rate_limits
                 where instid = ? and scope = ? and status = 1 and id <> ?
                """,
                Long.class,
                instId,
                scope.name(),
                excludeId == null ? "" : excludeId);
        return total != null && total > 0;
    }

    public void insert(RateLimitRule rule) {
        try {
            jdbcTemplate.update("""
                    insert into brainid_rate_limits
                        (id, instid, name, scope, limitcount, windowseconds, status, createdby)
                    values (?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    rule.id(),
                    rule.instId(),
                    rule.name(),
                    rule.scope().name(),
                    rule.limitCount(),
                    rule.windowSeconds(),
                    rule.status(),
                    rule.createdBy());
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("RATE_LIMIT_DUPLICATE",
                    "An enabled rate limit already exists for scope " + rule.scope(),
                    exception);
        }
    }

    public boolean update(RateLimitRule rule) {
        try {
            return jdbcTemplate.update("""
                    update brainid_rate_limits
                       set name = ?, scope = ?, limitcount = ?, windowseconds = ?, status = ?
                     where id = ? and instid = ?
                    """,
                    rule.name(),
                    rule.scope().name(),
                    rule.limitCount(),
                    rule.windowSeconds(),
                    rule.status(),
                    rule.id(),
                    rule.instId()) == 1;
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("RATE_LIMIT_DUPLICATE",
                    "An enabled rate limit already exists for scope " + rule.scope(),
                    exception);
        }
    }

    public boolean delete(String id, String instId) {
        return jdbcTemplate.update(
                "delete from brainid_rate_limits where id = ? and instid = ?",
                id,
                instId) == 1;
    }

    private static String scopeOrGlobal(String instId) {
        return instId == null || instId.isBlank() ? GLOBAL_INST_ID : instId;
    }

    private static RateLimitRule mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new RateLimitRule(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                RateLimitScope.valueOf(resultSet.getString("scope")),
                resultSet.getInt("limitcount"),
                resultSet.getInt("windowseconds"),
                resultSet.getInt("status"),
                resultSet.getString("createdby"),
                createdDate == null ? null : createdDate.toInstant());
    }
}