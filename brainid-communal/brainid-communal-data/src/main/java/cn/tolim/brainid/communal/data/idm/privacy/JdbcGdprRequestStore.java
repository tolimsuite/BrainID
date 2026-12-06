package cn.tolim.brainid.communal.data.idm.privacy;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
public class JdbcGdprRequestStore implements GdprRequestStore {

    private static final String COLUMNS = "r.id, r.instid, r.userid, u.username, r.type,"
            + " r.status, r.requesteddate, r.completeddate, r.detail";

    private static final String FROM = " from brainid_gdpr_requests r"
            + " left join brainid_userinfo u on u.id = r.userid and u.instid = r.instid";

    private static final RowMapper<GdprRequest> ROW_MAPPER = JdbcGdprRequestStore::mapRow;

    private final JdbcTemplate jdbcTemplate;

    public JdbcGdprRequestStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(GdprRequest request) {
        jdbcTemplate.update("""
                insert into brainid_gdpr_requests
                    (id, instid, userid, type, status, requesteddate, completeddate, detail)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                request.id(),
                request.instId(),
                request.userId(),
                request.type().name(),
                request.status().name(),
                Timestamp.from(request.requestedDate()),
                request.completedDate() == null
                        ? null : Timestamp.from(request.completedDate()),
                request.detail());
    }

    @Override
    public GdprRequest findById(String id, String instId) {
        List<GdprRequest> rows = jdbcTemplate.query(
                "select " + COLUMNS + FROM + " where r.id = ? and r.instid = ?",
                ROW_MAPPER,
                id,
                instId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public boolean existsPending(String instId, String userId, GdprRequestType type) {
        Boolean exists = jdbcTemplate.queryForObject("""
                select exists (
                    select 1
                    from brainid_gdpr_requests
                    where instid = ? and userid = ? and type = ? and status = ?
                )
                """,
                Boolean.class,
                instId,
                userId,
                type.name(),
                GdprRequestStatus.PENDING.name());
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public boolean complete(String id, String instId, Instant completedDate, String detail) {
        int updated = jdbcTemplate.update("""
                update brainid_gdpr_requests
                   set status = ?, completeddate = ?, detail = ?
                 where id = ? and instid = ? and status = ?
                """,
                GdprRequestStatus.COMPLETED.name(),
                Timestamp.from(completedDate),
                detail,
                id,
                instId,
                GdprRequestStatus.PENDING.name());
        return updated > 0;
    }

    @Override
    public List<GdprRequest> pageByUser(String instId, String userId, int offset, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + FROM
                        + " where r.instid = ? and r.userid = ?"
                        + " order by r.requesteddate desc, r.id desc limit ? offset ?",
                ROW_MAPPER,
                instId,
                userId,
                limit,
                offset);
    }

    @Override
    public long countByUser(String instId, String userId) {
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from brainid_gdpr_requests where instid = ? and userid = ?",
                Long.class,
                instId,
                userId);
        return total == null ? 0 : total;
    }

    @Override
    public List<GdprRequest> page(String instId, String userId, GdprRequestType type,
                                  GdprRequestStatus status, Set<String> orgIds,
                                  int offset, int limit) {
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        String sql = "select " + COLUMNS + FROM
                + " where r.instid = ?" + filters(userId, type, status, orgIds, arguments)
                + " order by r.requesteddate desc, r.id desc limit ? offset ?";
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql, ROW_MAPPER, arguments.toArray());
    }

    @Override
    public long count(String instId, String userId, GdprRequestType type,
                      GdprRequestStatus status, Set<String> orgIds) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select count(*) from brainid_gdpr_requests r"
                + " where r.instid = ?" + filters(userId, type, status, orgIds, arguments);
        arguments.add(0, instId);
        Long total = jdbcTemplate.queryForObject(sql, Long.class, arguments.toArray());
        return total == null ? 0 : total;
    }

    private static String filters(String userId, GdprRequestType type, GdprRequestStatus status,
                                  Set<String> orgIds, List<Object> arguments) {
        StringBuilder sql = new StringBuilder();
        if (userId != null && !userId.isBlank()) {
            sql.append(" and r.userid = ?");
            arguments.add(userId.trim());
        }
        if (type != null) {
            sql.append(" and r.type = ?");
            arguments.add(type.name());
        }
        if (status != null) {
            sql.append(" and r.status = ?");
            arguments.add(status.name());
        }
        if (orgIds != null) {
            sql.append(" and exists (select 1 from brainid_userinfo s"
                    + " where s.id = r.userid and s.instid = r.instid and s.orgid in (")
                    .append(orgIds.stream().map(id -> "?").collect(Collectors.joining(", ")))
                    .append("))");
            arguments.addAll(orgIds);
        }
        return sql.toString();
    }

    private static GdprRequest mapRow(ResultSet resultSet, int rowNum) throws SQLException {
        return new GdprRequest(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("userid"),
                resultSet.getString("username"),
                GdprRequestType.valueOf(resultSet.getString("type")),
                GdprRequestStatus.valueOf(resultSet.getString("status")),
                instant(resultSet.getTimestamp("requesteddate")),
                instant(resultSet.getTimestamp("completeddate")),
                resultSet.getString("detail"));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}