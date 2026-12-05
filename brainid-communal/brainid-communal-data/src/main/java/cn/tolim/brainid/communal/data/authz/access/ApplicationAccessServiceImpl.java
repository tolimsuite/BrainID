package cn.tolim.brainid.communal.data.authz.access;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ApplicationAccessServiceImpl implements ApplicationAccessService {

    private static final int ACTIVE = 1;

    private static final String APPLICATION_SELECT = """
            select id, appname, status
            from brainid_apps
            where id = ?
              and instid = ?
            """;

    private static final String SUBJECT_ACTIVE_SELECT = """
            select status
            from brainid_userinfo
            where id = ?
              and instid = ?
            """;

    private static final String ACCESS_SELECT = """
            select exists (
                select 1
                from brainid_access gp
                join brainid_groups g
                  on g.id = gp.groupid
                 and g.instid = gp.instid
                where gp.instid = ?
                  and gp.appid = ?
                  and g.status = 1
                  and (
                      g.groupcode = 'ROLE_ALL_USER'
                      or exists (
                          select 1
                          from brainid_group_member gm
                          where gm.instid = gp.instid
                            and gm.groupid = g.id
                            and gm.memberid = ?
                            and gm.type in ('USER', 'USER-DYNAMIC')
                      )
                  )
            )
            """;

    private final JdbcTemplate jdbcTemplate;
    private final boolean administratorBypass;

    public ApplicationAccessServiceImpl(
            JdbcTemplate jdbcTemplate,
            @Value("${brainid.authz.app-access.admin-bypass:true}")
            boolean administratorBypass) {
        this.jdbcTemplate = jdbcTemplate;
        this.administratorBypass = administratorBypass;
    }

    @Override
    public ApplicationAccessResult check(
            String instId, String appId, String userId, boolean administrator) {
        String requiredInstId = requireText("instId", instId);
        String requiredAppId = requireText("appId", appId);
        String requiredUserId = requireText("userId", userId);

        ApplicationTarget application = loadApplication(requiredInstId, requiredAppId);
        if (application.status() != ACTIVE
                || !isActiveSubject(requiredInstId, requiredUserId)) {
            return denied(application);
        }
        if (administrator && administratorBypass) {
            return allowed(application);
        }
        Boolean accessGranted = jdbcTemplate.queryForObject(
                ACCESS_SELECT,
                Boolean.class,
                requiredInstId,
                requiredAppId,
                requiredUserId);
        return Boolean.TRUE.equals(accessGranted)
                ? allowed(application)
                : denied(application);
    }

    private ApplicationTarget loadApplication(String instId, String appId) {
        List<ApplicationTarget> applications = jdbcTemplate.query(
                APPLICATION_SELECT,
                (resultSet, rowNumber) -> new ApplicationTarget(
                        resultSet.getString("id"),
                        resultSet.getString("appname"),
                        resultSet.getInt("status")),
                appId,
                instId);
        if (applications.isEmpty()) {
            throw new NotFoundException(
                    "APPLICATION_NOT_FOUND", "Application was not found: " + appId);
        }
        return applications.getFirst();
    }

    private boolean isActiveSubject(String instId, String userId) {
        List<Integer> statuses = jdbcTemplate.query(
                SUBJECT_ACTIVE_SELECT,
                (resultSet, rowNumber) -> resultSet.getInt("status"),
                userId,
                instId);
        return statuses.size() == 1 && statuses.getFirst() == ACTIVE;
    }

    private static ApplicationAccessResult allowed(ApplicationTarget application) {
        return new ApplicationAccessResult(true, application.id(), application.appName());
    }

    private static ApplicationAccessResult denied(ApplicationTarget application) {
        return new ApplicationAccessResult(false, application.id(), application.appName());
    }

    private static String requireText(String parameter, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(parameter + " must not be null or blank");
        }
        return value;
    }

    private record ApplicationTarget(String id, String appName, int status) {
    }
}