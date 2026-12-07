package cn.tolim.brainid.devicetrust;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Repository
public class JdbcTrustedDeviceRepository implements TrustedDeviceRepository {

    private static final String COLUMNS = "id, instid, userid, deviceid, name, platform,"
            + " truststate, lastseen, createddate, revokeddate";

    private static final RowMapper<TrustedDevice> ROW_MAPPER =
            JdbcTrustedDeviceRepository::mapRow;

    private final JdbcTemplate jdbcTemplate;

    public JdbcTrustedDeviceRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public TrustedDevice findById(String instId, String userId, String id) {
        List<TrustedDevice> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_trusted_devices"
                        + " where instid = ? and userid = ? and id = ?",
                ROW_MAPPER, instId, userId, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public TrustedDevice findByDeviceId(String instId, String userId, String deviceId) {
        List<TrustedDevice> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_trusted_devices"
                        + " where instid = ? and userid = ? and deviceid = ?",
                ROW_MAPPER, instId, userId, deviceId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public boolean existsTrusted(String deviceId) {
        Boolean exists = jdbcTemplate.queryForObject("""
                select exists (
                    select 1
                    from brainid_trusted_devices
                    where deviceid = ? and truststate = ?
                )
                """,
                Boolean.class, deviceId, TrustState.TRUSTED.value());
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public void insert(TrustedDevice device) {
        jdbcTemplate.update("""
                insert into brainid_trusted_devices
                    (id, instid, userid, deviceid, name, platform, truststate,
                     lastseen, createddate, revokeddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                device.id(),
                device.instId(),
                device.userId(),
                device.deviceId(),
                device.name(),
                device.platform(),
                device.trustState().value(),
                Timestamp.from(device.lastSeen()),
                Timestamp.from(device.createdDate()),
                device.revokedDate() == null ? null : Timestamp.from(device.revokedDate()));
    }

    @Override
    public void updateRegistration(String instId, String userId, String deviceId,
                                   String name, String platform, Instant lastSeen) {
        jdbcTemplate.update("""
                update brainid_trusted_devices
                   set name = ?, platform = ?, lastseen = ?, truststate = ?
                 where instid = ? and userid = ? and deviceid = ?
                """,
                name, platform, Timestamp.from(lastSeen), TrustState.TRUSTED.value(),
                instId, userId, deviceId);
    }

    @Override
    public void touchLastSeen(String instId, String userId, String deviceId, Instant lastSeen) {
        jdbcTemplate.update("""
                update brainid_trusted_devices
                   set lastseen = ?
                 where instid = ? and userid = ? and deviceid = ?
                """,
                Timestamp.from(lastSeen), instId, userId, deviceId);
    }

    @Override
    public void revoke(String instId, String userId, String id, Instant revokedDate) {
        jdbcTemplate.update("""
                update brainid_trusted_devices
                   set truststate = ?, revokeddate = ?
                 where instid = ? and userid = ? and id = ?
                """,
                TrustState.REVOKED.value(), Timestamp.from(revokedDate), instId, userId, id);
    }

    @Override
    public int revokeAllTrusted(String instId, String userId, Instant revokedDate) {
        return jdbcTemplate.update("""
                update brainid_trusted_devices
                   set truststate = ?, revokeddate = ?
                 where instid = ? and userid = ? and truststate = ?
                """,
                TrustState.REVOKED.value(), Timestamp.from(revokedDate), instId, userId,
                TrustState.TRUSTED.value());
    }

    @Override
    public List<TrustedDevice> pageByUser(String instId, String userId, int offset, int limit) {
        return pageByUser(instId, userId, null, null, offset, limit);
    }

    @Override
    public long countByUser(String instId, String userId) {
        return countByUser(instId, userId, null, null);
    }

    @Override
    public List<TrustedDevice> pageByUser(String instId, String userId, String query,
                                          TrustState state, int offset, int limit) {
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        arguments.add(userId);
        String sql = "select " + COLUMNS + " from brainid_trusted_devices"
                + " where instid = ? and userid = ?" + filters(query, state, arguments)
                + " order by createddate desc, id desc limit ? offset ?";
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql, ROW_MAPPER, arguments.toArray());
    }

    @Override
    public long countByUser(String instId, String userId, String query, TrustState state) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select count(*) from brainid_trusted_devices"
                + " where instid = ? and userid = ?" + filters(query, state, arguments);
        arguments.add(0, instId);
        arguments.add(1, userId);
        Long total = jdbcTemplate.queryForObject(sql, Long.class, arguments.toArray());
        return total == null ? 0 : total;
    }

    private static String filters(String query, TrustState state, List<Object> arguments) {
        StringBuilder sql = new StringBuilder();
        if (query != null) {
            String pattern = "%" + query + "%";
            sql.append(" and (name ilike ? or deviceid ilike ? or platform ilike ?)");
            arguments.add(pattern);
            arguments.add(pattern);
            arguments.add(pattern);
        }
        if (state != null) {
            sql.append(" and truststate = ?");
            arguments.add(state.value());
        }
        return sql.toString();
    }

    private static TrustedDevice mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp revokedDate = resultSet.getTimestamp("revokeddate");
        return new TrustedDevice(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("userid"),
                resultSet.getString("deviceid"),
                resultSet.getString("name"),
                resultSet.getString("platform"),
                TrustState.from(resultSet.getString("truststate")),
                resultSet.getTimestamp("lastseen").toInstant(),
                resultSet.getTimestamp("createddate").toInstant(),
                revokedDate == null ? null : revokedDate.toInstant());
    }
}