package cn.tolim.brainid.communal.data.authz.access;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.authorization.EffectiveRoleService;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.authorization.PolicyMatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class ApplicationAccessServiceImpl implements ApplicationAccessService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ApplicationAccessServiceImpl.class);

    private static final int ACTIVE = 1;

    private static final String ACCESS_POLICY_ACTION = "access";

    private static final String APPLICATION_SELECT = """
            select id, appname, status
            from brainid_apps
            where id = ?
              and instid = ?
            """;

    private static final String SUBJECT_SELECT = """
            select status, orgid
            from brainid_userinfo
            where id = ?
              and instid = ?
            """;

    private static final String ACCESS_SELECT = """
            select (
                exists (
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
                or exists (
                    select 1
                    from brainid_user_grants ug
                    where ug.instid = ?
                      and ug.appid = ?
                      and ug.userid = ?
                )
                or exists (
                    select 1
                    from brainid_project_grants pg
                    join brainid_userinfo u
                      on u.instid = pg.instid
                     and u.id = ?
                    where pg.instid = ?
                      and pg.appid = ?
                      and u.orgid is not null
                      and pg.orgid = u.orgid
                )
            )
            """;

    private final JdbcTemplate jdbcTemplate;
    private final EffectiveRoleService effectiveRoleService;
    private final PolicyEngine policyEngine;
    private final boolean administratorBypass;

    public ApplicationAccessServiceImpl(
            JdbcTemplate jdbcTemplate,
            EffectiveRoleService effectiveRoleService,
            PolicyEngine policyEngine,
            @Value("${brainid.authz.app-access.admin-bypass:true}")
            boolean administratorBypass) {
        this.jdbcTemplate = jdbcTemplate;
        this.effectiveRoleService = effectiveRoleService;
        this.policyEngine = policyEngine;
        this.administratorBypass = administratorBypass;
    }

    @Override
    public ApplicationAccessResult check(
            String instId, String appId, String userId, boolean administrator) {
        String requiredInstId = requireText("instId", instId);
        String requiredAppId = requireText("appId", appId);
        String requiredUserId = requireText("userId", userId);

        ApplicationTarget application = loadApplication(requiredInstId, requiredAppId);
        Subject subject = loadSubject(requiredInstId, requiredUserId);
        if (application.status() != ACTIVE || subject == null || subject.status() != ACTIVE) {
            return denied(application);
        }
        if (administrator && administratorBypass) {
            return allowed(application);
        }
        if (Boolean.TRUE.equals(grantedBySql(requiredInstId, requiredAppId, requiredUserId))) {
            return allowed(application);
        }
        return policyAllows(requiredInstId, requiredAppId, requiredUserId, subject.orgId())
                ? allowed(application)
                : denied(application);
    }

    private Boolean grantedBySql(String instId, String appId, String userId) {
        return jdbcTemplate.queryForObject(
                ACCESS_SELECT,
                Boolean.class,
                instId,
                appId,
                userId,
                instId,
                appId,
                userId,
                userId,
                instId,
                appId);
    }

    private boolean policyAllows(String instId, String appId, String userId, String orgId) {
        String object = "app:" + appId;
        boolean allowed = false;
        for (String role : effectiveRoleService.effectiveRoles(instId, appId, userId, orgId)) {
            // A deny in any applicable domain wins, so decisions are checked before granting.
            PolicyMatcher.Decision organization = policyEngine.decideForOrg(instId, orgId, role,
                    object, ACCESS_POLICY_ACTION, Map.of());
            if (organization == PolicyMatcher.Decision.DENY) {
                return false;
            }
            PolicyMatcher.Decision application = policyEngine.decide(instId, role, appId,
                    object, ACCESS_POLICY_ACTION, Map.of());
            if (application == PolicyMatcher.Decision.DENY) {
                return false;
            }
            if (organization == PolicyMatcher.Decision.ALLOW
                    || application == PolicyMatcher.Decision.ALLOW) {
                allowed = true;
            }
        }
        return allowed;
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

    private Subject loadSubject(String instId, String userId) {
        List<Subject> subjects = jdbcTemplate.query(
                SUBJECT_SELECT,
                (resultSet, rowNumber) -> new Subject(
                        resultSet.getInt("status"),
                        resultSet.getString("orgid")),
                userId,
                instId);
        return subjects.size() == 1 ? subjects.getFirst() : null;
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

    private record Subject(int status, String orgId) {
    }
}
