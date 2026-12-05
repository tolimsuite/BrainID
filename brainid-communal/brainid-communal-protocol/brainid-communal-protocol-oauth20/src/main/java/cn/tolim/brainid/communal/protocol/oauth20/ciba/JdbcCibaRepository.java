package cn.tolim.brainid.communal.protocol.oauth20.ciba;

import cn.tolim.brainid.communal.protocol.oauth20.common.AuthorizationState;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcCibaRepository implements CibaRepository {

    private static final String SELECT_COLUMNS = "select id, instid, clientid, authreqid, userid, scopes, "
            + "binding_message, status, interval_seconds, expires, lastpoll, createddate from brainid_oauth_ciba";

    private static final RowMapper<CibaRequest> ROW_MAPPER = JdbcCibaRepository::mapRow;

    private final JdbcTemplate jdbcTemplate;

    public JdbcCibaRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(CibaRequest cibaRequest) {
        jdbcTemplate.update("insert into brainid_oauth_ciba (id, instid, clientid, authreqid, userid, scopes, "
                        + "binding_message, status, interval_seconds, expires, lastpoll, createddate) "
                        + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                cibaRequest.id(),
                cibaRequest.instId(),
                cibaRequest.clientId(),
                cibaRequest.authReqId(),
                cibaRequest.userId(),
                cibaRequest.scope(),
                cibaRequest.bindingMessage(),
                cibaRequest.status().name(),
                cibaRequest.intervalSeconds(),
                Timestamp.from(cibaRequest.expiresAt()),
                toTimestamp(cibaRequest.lastPoll()),
                Timestamp.from(cibaRequest.createdDate()));
    }

    @Override
    public Optional<CibaRequest> findByAuthReqId(String authReqId) {
        List<CibaRequest> rows = jdbcTemplate.query(
                SELECT_COLUMNS + " where authreqid = ? order by createddate desc", ROW_MAPPER, authReqId);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    @Override
    public List<CibaRequest> findPendingByUserId(String userId) {
        return jdbcTemplate.query(
                SELECT_COLUMNS + " where userid = ? and status = ? order by createddate desc",
                ROW_MAPPER, userId, AuthorizationState.PENDING.name());
    }

    @Override
    public boolean markApproved(String id, String userId) {
        return jdbcTemplate.update("update brainid_oauth_ciba set status = ?, userid = ? "
                        + "where id = ? and status = ?",
                AuthorizationState.APPROVED.name(), userId, id, AuthorizationState.PENDING.name()) == 1;
    }

    @Override
    public boolean markDenied(String id) {
        return jdbcTemplate.update("update brainid_oauth_ciba set status = ? where id = ? and status = ?",
                AuthorizationState.DENIED.name(), id, AuthorizationState.PENDING.name()) == 1;
    }

    @Override
    public boolean markConsumed(String id) {
        return jdbcTemplate.update("update brainid_oauth_ciba set status = ? where id = ? and status = ?",
                AuthorizationState.CONSUMED.name(), id, AuthorizationState.APPROVED.name()) == 1;
    }

    @Override
    public boolean markExpired(String id) {
        return jdbcTemplate.update("update brainid_oauth_ciba set status = ? where id = ? and status in (?, ?)",
                AuthorizationState.EXPIRED.name(), id,
                AuthorizationState.PENDING.name(), AuthorizationState.APPROVED.name()) == 1;
    }

    @Override
    public void updatePoll(String id, Instant lastPoll, int intervalSeconds) {
        jdbcTemplate.update("update brainid_oauth_ciba set lastpoll = ?, interval_seconds = ? where id = ?",
                Timestamp.from(lastPoll), intervalSeconds, id);
    }

    private static Timestamp toTimestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static CibaRequest mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new CibaRequest(
                rs.getString("id"),
                rs.getString("instid"),
                rs.getString("clientid"),
                rs.getString("authreqid"),
                rs.getString("userid"),
                rs.getString("scopes"),
                rs.getString("binding_message"),
                AuthorizationState.valueOf(rs.getString("status")),
                rs.getInt("interval_seconds"),
                toInstant(rs.getTimestamp("expires")),
                toInstant(rs.getTimestamp("lastpoll")),
                toInstant(rs.getTimestamp("createddate")));
    }
}