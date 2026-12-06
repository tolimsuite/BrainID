package cn.tolim.brainid.communal.authentication.core.session.policy;

import cn.tolim.brainid.communal.data.common.entity.WebContext;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class SessionPolicyStore {

    private static final String SELECT_COLUMNS =
            "select id, instid, max_concurrent, idle_timeout_seconds, absolute_timeout_seconds,"
                    + " status, createdby, createddate, modifiedby, modifieddate"
                    + " from brainid_session_policies";

    private static final String ACTIVE_BY_INST_STATEMENT =
            SELECT_COLUMNS + " where instid = ? and status = 1 order by createddate desc limit 1";

    private static final String BY_ID_STATEMENT =
            SELECT_COLUMNS + " where id = ? and instid = ?";

    private static final String PAGE_STATEMENT =
            SELECT_COLUMNS + " where instid = ? order by createddate desc limit ? offset ?";

    private static final String COUNT_STATEMENT =
            "select count(*) from brainid_session_policies where instid = ?";

    private static final String INSERT_STATEMENT =
            "insert into brainid_session_policies (id, instid, max_concurrent,"
                    + " idle_timeout_seconds, absolute_timeout_seconds, status, createdby,"
                    + " createddate, modifiedby, modifieddate)"
                    + " values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE_STATEMENT =
            "update brainid_session_policies set max_concurrent = ?, idle_timeout_seconds = ?,"
                    + " absolute_timeout_seconds = ?, status = ?, modifiedby = ?, modifieddate = ?"
                    + " where id = ? and instid = ?";

    private static final String DELETE_STATEMENT =
            "delete from brainid_session_policies where id = ? and instid = ?";

    private final JdbcTemplate jdbcTemplate;

    public SessionPolicyStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<SessionPolicyRecord> findActive(String instId) {
        List<SessionPolicyRecord> policies = jdbcTemplate.query(
                ACTIVE_BY_INST_STATEMENT,
                (rs, rowNum) -> mapRow(rs),
                instId);
        return policies.isEmpty() ? Optional.empty() : Optional.of(policies.get(0));
    }

    public Optional<SessionPolicyRecord> findById(String id, String instId) {
        List<SessionPolicyRecord> policies = jdbcTemplate.query(
                BY_ID_STATEMENT,
                (rs, rowNum) -> mapRow(rs),
                id, instId);
        return policies.isEmpty() ? Optional.empty() : Optional.of(policies.get(0));
    }

    public List<SessionPolicyRecord> page(String instId, int offset, int limit) {
        return jdbcTemplate.query(
                PAGE_STATEMENT,
                (rs, rowNum) -> mapRow(rs),
                instId, limit, offset);
    }

    public long count(String instId) {
        Long count = jdbcTemplate.queryForObject(COUNT_STATEMENT, Long.class, instId);
        return count == null ? 0 : count;
    }

    public boolean existsForInst(String instId) {
        return count(instId) > 0;
    }

    public SessionPolicyRecord insert(String instId, int maxConcurrent, long idleTimeoutSeconds,
                                      long absoluteTimeoutSeconds, int status, String createdBy) {
        Instant now = Instant.now();
        SessionPolicyRecord policy = new SessionPolicyRecord(
                WebContext.genId(), instId, maxConcurrent, idleTimeoutSeconds,
                absoluteTimeoutSeconds, status, createdBy, now, null, null);
        jdbcTemplate.update(INSERT_STATEMENT,
                policy.id(), policy.instId(), policy.maxConcurrent(), policy.idleTimeoutSeconds(),
                policy.absoluteTimeoutSeconds(), policy.status(), policy.createdBy(),
                Timestamp.from(policy.createdDate()), null, null);
        return policy;
    }

    public boolean update(String id, String instId, int maxConcurrent, long idleTimeoutSeconds,
                          long absoluteTimeoutSeconds, int status, String modifiedBy) {
        return jdbcTemplate.update(UPDATE_STATEMENT,
                maxConcurrent, idleTimeoutSeconds, absoluteTimeoutSeconds, status, modifiedBy,
                Timestamp.from(Instant.now()), id, instId) > 0;
    }

    public boolean delete(String id, String instId) {
        return jdbcTemplate.update(DELETE_STATEMENT, id, instId) > 0;
    }

    private static SessionPolicyRecord mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new SessionPolicyRecord(
                rs.getString("id"),
                rs.getString("instid"),
                rs.getInt("max_concurrent"),
                rs.getLong("idle_timeout_seconds"),
                rs.getLong("absolute_timeout_seconds"),
                rs.getInt("status"),
                rs.getString("createdby"),
                toInstant(rs.getTimestamp("createddate")),
                rs.getString("modifiedby"),
                toInstant(rs.getTimestamp("modifieddate")));
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}