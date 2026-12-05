package cn.tolim.brainid.communal.protocol.oauth20.device;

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
public class JdbcDeviceCodeRepository implements DeviceCodeRepository {

    private static final String SELECT_COLUMNS = "select id, instid, clientid, devicecode, usercode, scopes, userid, "
            + "status, interval_seconds, expires, lastpoll, createddate from brainid_oauth_device_codes";

    private static final RowMapper<DeviceCode> ROW_MAPPER = JdbcDeviceCodeRepository::mapRow;

    private final JdbcTemplate jdbcTemplate;

    public JdbcDeviceCodeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(DeviceCode deviceCode) {
        jdbcTemplate.update("insert into brainid_oauth_device_codes (id, instid, clientid, devicecode, usercode, "
                        + "scopes, userid, status, interval_seconds, expires, lastpoll, createddate) "
                        + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                deviceCode.id(),
                deviceCode.instId(),
                deviceCode.clientId(),
                deviceCode.deviceCodeHash(),
                deviceCode.userCodeHash(),
                deviceCode.scope(),
                deviceCode.userId(),
                deviceCode.status().name(),
                deviceCode.intervalSeconds(),
                Timestamp.from(deviceCode.expiresAt()),
                toTimestamp(deviceCode.lastPoll()),
                Timestamp.from(deviceCode.createdDate()));
    }

    @Override
    public Optional<DeviceCode> findByDeviceCodeHash(String deviceCodeHash) {
        return first(SELECT_COLUMNS + " where devicecode = ? order by createddate desc", deviceCodeHash);
    }

    @Override
    public Optional<DeviceCode> findByUserCodeHash(String userCodeHash) {
        return first(SELECT_COLUMNS + " where usercode = ? order by createddate desc", userCodeHash);
    }

    @Override
    public boolean markApproved(String id, String userId) {
        return jdbcTemplate.update("update brainid_oauth_device_codes set status = ?, userid = ? "
                        + "where id = ? and status = ?",
                AuthorizationState.APPROVED.name(), userId, id, AuthorizationState.PENDING.name()) == 1;
    }

    @Override
    public boolean markDenied(String id) {
        return jdbcTemplate.update("update brainid_oauth_device_codes set status = ? where id = ? and status = ?",
                AuthorizationState.DENIED.name(), id, AuthorizationState.PENDING.name()) == 1;
    }

    @Override
    public boolean markConsumed(String id) {
        return jdbcTemplate.update("update brainid_oauth_device_codes set status = ? where id = ? and status = ?",
                AuthorizationState.CONSUMED.name(), id, AuthorizationState.APPROVED.name()) == 1;
    }

    @Override
    public boolean markExpired(String id) {
        return jdbcTemplate.update("update brainid_oauth_device_codes set status = ? "
                        + "where id = ? and status in (?, ?)",
                AuthorizationState.EXPIRED.name(), id,
                AuthorizationState.PENDING.name(), AuthorizationState.APPROVED.name()) == 1;
    }

    @Override
    public void updatePoll(String id, Instant lastPoll, int intervalSeconds) {
        jdbcTemplate.update("update brainid_oauth_device_codes set lastpoll = ?, interval_seconds = ? where id = ?",
                Timestamp.from(lastPoll), intervalSeconds, id);
    }

    private Optional<DeviceCode> first(String sql, Object argument) {
        List<DeviceCode> rows = jdbcTemplate.query(sql, ROW_MAPPER, argument);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    private static Timestamp toTimestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static DeviceCode mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new DeviceCode(
                rs.getString("id"),
                rs.getString("instid"),
                rs.getString("clientid"),
                rs.getString("devicecode"),
                rs.getString("usercode"),
                rs.getString("scopes"),
                rs.getString("userid"),
                AuthorizationState.valueOf(rs.getString("status")),
                rs.getInt("interval_seconds"),
                toInstant(rs.getTimestamp("expires")),
                toInstant(rs.getTimestamp("lastpoll")),
                toInstant(rs.getTimestamp("createddate")));
    }
}