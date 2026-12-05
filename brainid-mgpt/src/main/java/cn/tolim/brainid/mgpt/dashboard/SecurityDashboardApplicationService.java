package cn.tolim.brainid.mgpt.dashboard;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class SecurityDashboardApplicationService {

    // A failed login is any login history row that did not record the success message.
    private static final String FAILED_LOGIN_FILTER = "coalesce(message, '') <> 'success'";

    private static final int ACTIVE_SESSION_WINDOW_HOURS = 24;

    private final JdbcTemplate jdbcTemplate;
    private final MilestoneRepository milestoneRepository;

    public SecurityDashboardApplicationService(JdbcTemplate jdbcTemplate,
                                               MilestoneRepository milestoneRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.milestoneRepository = milestoneRepository;
    }

    @Transactional(readOnly = true)
    public SecurityDashboardViews.SecurityReport security(UserInfo currentUser) {
        String instId = currentUser.getInstId();
        return new SecurityDashboardViews.SecurityReport(
                failedLoginsByDay(instId),
                failedLoginsByReason(instId),
                riskyLogins(instId),
                mfaAdoption(instId),
                activeSessions(instId),
                invitations(instId),
                events(instId));
    }

    @Transactional(readOnly = true)
    public List<Milestone> milestones(UserInfo currentUser) {
        Map<MilestoneKey, java.time.Instant> dates =
                milestoneRepository.achievementDates(currentUser.getInstId());
        return Milestones.evaluate(dates);
    }

    private List<SecurityDashboardViews.FailedLoginDay> failedLoginsByDay(String instId) {
        return jdbcTemplate.query("""
                select date(logintime) as loginday, count(*) as total
                  from brainid_history_login
                 where instid = ? and """ + FAILED_LOGIN_FILTER + """
                   and logintime >= current_date - interval '30 day'
                 group by loginday
                 order by loginday
                """,
                (resultSet, rowNumber) -> new SecurityDashboardViews.FailedLoginDay(
                        resultSet.getDate("loginday").toLocalDate(),
                        resultSet.getLong("total")),
                instId);
    }

    private List<SecurityDashboardViews.FailedLoginReason> failedLoginsByReason(String instId) {
        return jdbcTemplate.query("""
                select coalesce(message, 'unknown') as reason, count(*) as total
                  from brainid_history_login
                 where instid = ? and """ + FAILED_LOGIN_FILTER + """
                   and logintime >= current_date - interval '30 day'
                 group by reason
                 order by total desc, reason
                """,
                (resultSet, rowNumber) -> new SecurityDashboardViews.FailedLoginReason(
                        resultSet.getString("reason"),
                        resultSet.getLong("total")),
                instId);
    }

    private SecurityDashboardViews.RiskyLogins riskyLogins(String instId) {
        return jdbcTemplate.queryForObject("""
                select count(*) filter (where level = 'LOW') as low,
                       count(*) filter (where level = 'MEDIUM') as medium,
                       count(*) filter (where level = 'HIGH') as high
                  from brainid_login_risk
                 where instid = ?
                   and createddate >= current_date - interval '30 day'
                """,
                (resultSet, rowNumber) -> new SecurityDashboardViews.RiskyLogins(
                        resultSet.getLong("low"),
                        resultSet.getLong("medium"),
                        resultSet.getLong("high")),
                instId);
    }

    private SecurityDashboardViews.MfaAdoption mfaAdoption(String instId) {
        return jdbcTemplate.queryForObject("""
                select count(*) filter (
                           where sharedsecret is not null and sharedsecret <> ''
                       ) as userswithmfa,
                       count(*) as totalactiveusers
                  from brainid_userinfo
                 where instid = ? and status = 1
                """,
                (resultSet, rowNumber) -> {
                    long usersWithMfa = resultSet.getLong("userswithmfa");
                    long totalActiveUsers = resultSet.getLong("totalactiveusers");
                    return new SecurityDashboardViews.MfaAdoption(usersWithMfa, totalActiveUsers,
                            percentage(usersWithMfa, totalActiveUsers));
                },
                instId);
    }

    private long activeSessions(String instId) {
        // A session row is only closed when the session ends explicitly, so the flag alone counts
        // abandoned rows; the window keeps the metric tied to sessions opened recently.
        Long total = jdbcTemplate.queryForObject("""
                select count(*) from brainid_history_login
                 where instid = ? and sessionstatus = 1
                   and logintime >= current_timestamp - make_interval(hours => ?)
                """, Long.class, instId, ACTIVE_SESSION_WINDOW_HOURS);
        return total == null ? 0L : total;
    }

    private SecurityDashboardViews.InvitationSummary invitations(String instId) {
        return jdbcTemplate.queryForObject("""
                select count(*) filter (
                           where status = 'PENDING' and expires > current_timestamp
                       ) as pending,
                       count(*) filter (
                           where status = 'ACCEPTED'
                             and accepteddate >= current_date - interval '30 day'
                       ) as accepted
                  from brainid_invitations
                 where instid = ?
                """,
                (resultSet, rowNumber) -> new SecurityDashboardViews.InvitationSummary(
                        resultSet.getLong("pending"),
                        resultSet.getLong("accepted")),
                instId);
    }

    private SecurityDashboardViews.EventSummary events(String instId) {
        List<SecurityDashboardViews.EventTypeCount> byType = new ArrayList<>(
                jdbcTemplate.query("""
                        select coalesce(eventtype, 'unknown') as eventtype, count(*) as total
                          from brainid_event
                         where instid = ?
                           and occurreddate >= current_date - interval '30 day'
                         group by eventtype
                         order by total desc, eventtype
                        """,
                        (resultSet, rowNumber) -> new SecurityDashboardViews.EventTypeCount(
                                resultSet.getString("eventtype"),
                                resultSet.getLong("total")),
                        instId));
        long total = byType.stream().mapToLong(SecurityDashboardViews.EventTypeCount::count).sum();
        return new SecurityDashboardViews.EventSummary(total, List.copyOf(byType));
    }

    private static BigDecimal percentage(long part, long total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(part * 100.0 / total).setScale(1, RoundingMode.HALF_UP);
    }
}