package cn.tolim.brainid.communal.data.authorization;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class EffectiveRoleService {

    private static final String EFFECTIVE_ROLES = """
            select roleid from brainid_user_grants
            where instid = ? and appid = ? and userid = ?
            union
            select roleid from brainid_project_grants
            where instid = ? and appid = ? and orgid = ?
            union
            select r.id from brainid_role_member rm
            join brainid_roles r
              on r.id = rm.roleid
             and r.instid = rm.instid
            where rm.instid = ?
              and rm.memberid = ?
              and r.appid = ?
              and rm.type in ('USER', 'USER-DYNAMIC')
            """;

    private final JdbcTemplate jdbcTemplate;

    public EffectiveRoleService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Set<String> effectiveRoles(String instId, String appId, String userId, String orgId) {
        List<String> roles = jdbcTemplate.queryForList(EFFECTIVE_ROLES, String.class,
                instId, appId, userId,
                instId, appId, orgId,
                instId, userId, appId);
        return new LinkedHashSet<>(roles);
    }
}