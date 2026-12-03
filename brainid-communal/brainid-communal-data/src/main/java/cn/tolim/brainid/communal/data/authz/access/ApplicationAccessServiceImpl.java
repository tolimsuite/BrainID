package cn.tolim.brainid.communal.data.authz.access;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.ApplicationAccessResult;
import cn.tolim.brainid.communal.data.authz.decision.ApplicationAccessService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.authz.decision.DecisionReason;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class ApplicationAccessServiceImpl implements ApplicationAccessService {

    private static final int ACTIVE = 1;

    private static final String APPLICATION_SELECT = """
            select id, appname, instid, accessmode, datadefault, status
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
                from brainid_access a
                where a.instid = ?
                  and a.appid = ?
                  and a.status = 1
                  and (
                      a.subject_type = 'ALL'
                      or (a.subject_type = 'USER' and a.subject_id = ?)
                      or (a.subject_type = 'GROUP' and exists (
                          select 1
                          from brainid_groups g
                          where g.id = a.subject_id
                            and g.instid = a.instid
                            and g.status = 1
                            and (
                                g.groupcode = 'ROLE_ALL_USER'
                                or exists (
                                    select 1
                                    from brainid_group_member gm
                                    where gm.instid = a.instid
                                      and gm.groupid = g.id
                                      and gm.memberid = ?
                                      and gm.type in ('USER', 'USER-DYNAMIC')
                                )
                            )
                      ))
                      or (a.subject_type = 'ORG' and exists (
                          select 1
                          from brainid_userinfo u
                          join brainid_organizations o
                            on o.id = u.departmentid
                           and o.instid = u.instid
                          join brainid_organizations t
                            on t.id = a.subject_id
                           and t.instid = a.instid
                          where u.id = ?
                            and u.instid = a.instid
                            and u.status = 1
                            and t.status = 1
                            and (
                                o.id = t.id
                                or (a.include_descendants = 1
                                    and t.codepath is not null
                                    and rtrim(t.codepath, '/') <> ''
                                    and (
                                        o.codepath = rtrim(t.codepath, '/')
                                        or o.codepath like rtrim(t.codepath, '/') || '/%'
                                    ))
                            )
                      ))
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

        AuthorizationApplication application = loadApplication(requiredInstId, requiredAppId);
        if (application.status() != ACTIVE) {
            return denied(DecisionReason.APP_DISABLED, application);
        }
        if (!isActiveSubject(requiredInstId, requiredUserId)) {
            return denied(DecisionReason.SUBJECT_DISABLED, application);
        }
        if (administrator && administratorBypass) {
            return allowed(application);
        }
        if (application.accessMode() == AccessMode.OPEN) {
            return allowed(application);
        }

        Boolean accessGranted = jdbcTemplate.queryForObject(
                ACCESS_SELECT,
                Boolean.class,
                requiredInstId,
                requiredAppId,
                requiredUserId,
                requiredUserId,
                requiredUserId);
        if (Boolean.TRUE.equals(accessGranted)) {
            return allowed(application);
        }
        return denied(DecisionReason.APP_ACCESS_DENIED, application);
    }

    private AuthorizationApplication loadApplication(String instId, String appId) {
        List<AuthorizationApplication> applications = jdbcTemplate.query(
                APPLICATION_SELECT,
                (resultSet, rowNumber) -> new AuthorizationApplication(
                        resultSet.getString("id"),
                        resultSet.getString("appname"),
                        resultSet.getString("instid"),
                        parseAccessMode(resultSet.getString("accessmode")),
                        parseDataDefault(resultSet.getString("datadefault")),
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

    private static ApplicationAccessResult allowed(AuthorizationApplication application) {
        return new ApplicationAccessResult(true, null, application);
    }

    private static ApplicationAccessResult denied(
            DecisionReason reason, AuthorizationApplication application) {
        return new ApplicationAccessResult(false, reason, application);
    }

    private static AccessMode parseAccessMode(String value) {
        try {
            return AccessMode.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (NullPointerException | IllegalArgumentException exception) {
            throw new IllegalStateException("Invalid application access mode: " + value, exception);
        }
    }

    private static DataDefault parseDataDefault(String value) {
        try {
            return DataDefault.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (NullPointerException | IllegalArgumentException exception) {
            throw new IllegalStateException("Invalid application data default: " + value, exception);
        }
    }

    private static String requireText(String parameter, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(parameter + " must not be null or blank");
        }
        return value;
    }
}
