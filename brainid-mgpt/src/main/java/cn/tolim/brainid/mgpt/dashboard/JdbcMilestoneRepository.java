package cn.tolim.brainid.mgpt.dashboard;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Repository
public class JdbcMilestoneRepository implements MilestoneRepository {

    private static final String SUCCESSFUL_LOGIN = "success";

    private static final String PREFIX = "/apis/brainid.tolim.cn/v1alpha1";

    private final JdbcTemplate jdbcTemplate;

    public JdbcMilestoneRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Map<MilestoneKey, Instant> achievementDates(String instId) {
        Map<MilestoneKey, Instant> dates = new EnumMap<>(MilestoneKey.class);
        put(dates, MilestoneKey.FIRST_USER, firstDate("""
                select min(createddate) from brainid_userinfo where instid = ?
                """, instId));
        put(dates, MilestoneKey.TEN_USERS, tenthUserDate(instId));
        put(dates, MilestoneKey.FIRST_LOGIN, firstDate("""
                select min(logintime) from brainid_history_login
                 where instid = ? and message = ?
                """, instId, SUCCESSFUL_LOGIN));
        put(dates, MilestoneKey.FIRST_APP, firstDate("""
                select min(createddate) from brainid_apps where instid = ?
                """, instId));
        put(dates, MilestoneKey.FIRST_MFA_USER, firstMfaBinding(instId));
        put(dates, MilestoneKey.FIRST_INVITATION_ACCEPTED, firstDate("""
                select min(accepteddate) from brainid_invitations
                 where instid = ? and accepteddate is not null
                """, instId));
        put(dates, MilestoneKey.FIRST_WEBHOOK, firstDate("""
                select min(createddate) from brainid_webhook_subscription where instid = ?
                """, instId));
        return dates;
    }

    // The audit trail records the MFA binding call itself, unlike modifieddate which any profile
    // update moves, so only a successful bind (2xx) marries the milestone to its own timestamp.
    private Instant firstMfaBinding(String instId) {
        return firstDate("""
                select min(occurreddate) from brainid_event
                 where instid = ? and eventtype = 'API_CALL'
                   and aggregateid in (?, ?)
                   and coalesce(payload, '') like '%"status":2%'
                """, instId,
                "POST " + PREFIX + "/uc/mfa/totp/bind",
                "POST " + PREFIX + "/uc/mfa/hotp/bind");
    }

    private Instant firstDate(String sql, Object... arguments) {
        Timestamp timestamp = jdbcTemplate.queryForObject(sql, Timestamp.class, arguments);
        return timestamp == null ? null : timestamp.toInstant();
    }

    private Instant tenthUserDate(String instId) {
        List<Timestamp> timestamps = jdbcTemplate.queryForList("""
                select createddate from brainid_userinfo
                 where instid = ? order by createddate, id limit 1 offset 9
                """, Timestamp.class, instId);
        if (timestamps.isEmpty() || timestamps.getFirst() == null) {
            return null;
        }
        return timestamps.getFirst().toInstant();
    }

    private static void put(Map<MilestoneKey, Instant> dates, MilestoneKey key, Instant value) {
        if (value != null) {
            dates.put(key, value);
        }
    }
}