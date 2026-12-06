package cn.tolim.brainid.communal.data.idm.privacy;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcPrivacyDataStore implements PrivacyDataStore {

    private final JdbcTemplate jdbcTemplate;

    public JdbcPrivacyDataStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<LoginSessionSummary> recentSessions(String instId, String userId, int limit) {
        return jdbcTemplate.query("""
                select logintime, logouttime, sourceip, browser, platform, provider, sessionstatus
                  from brainid_history_login
                 where instid = ? and userid = ?
                 order by logintime desc, id desc
                 limit ?
                """,
                JdbcPrivacyDataStore::mapSession,
                instId,
                userId,
                limit);
    }

    @Override
    public AuditSummary auditSummary(String instId, String userId, int typeLimit) {
        AuditSummary totals = jdbcTemplate.queryForObject("""
                select count(*) as total, max(occurreddate) as lastoccurred
                  from brainid_event
                 where instid = ?
                   and (actorid = ? or (aggregate = 'user' and aggregateid = ?))
                """,
                (resultSet, rowNum) -> new AuditSummary(
                        resultSet.getLong("total"),
                        instant(resultSet.getTimestamp("lastoccurred")),
                        List.of()),
                instId,
                userId,
                userId);
        if (totals == null) {
            return new AuditSummary(0, null, List.of());
        }
        List<AuditSummary.TypeCount> types = jdbcTemplate.query("""
                select eventtype, count(*) as total
                  from brainid_event
                 where instid = ?
                   and (actorid = ? or (aggregate = 'user' and aggregateid = ?))
                 group by eventtype
                 order by total desc, eventtype
                 limit ?
                """,
                (resultSet, rowNum) -> new AuditSummary.TypeCount(
                        resultSet.getString("eventtype"),
                        resultSet.getLong("total")),
                instId,
                userId,
                userId,
                typeLimit);
        return new AuditSummary(totals.totalEvents(), totals.lastOccurredDate(), types);
    }

    private static LoginSessionSummary mapSession(ResultSet resultSet, int rowNum)
            throws SQLException {
        return new LoginSessionSummary(
                instant(resultSet.getTimestamp("logintime")),
                instant(resultSet.getTimestamp("logouttime")),
                resultSet.getString("sourceip"),
                resultSet.getString("browser"),
                resultSet.getString("platform"),
                resultSet.getString("provider"),
                resultSet.getInt("sessionstatus"));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}