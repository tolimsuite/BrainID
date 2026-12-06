package cn.tolim.brainid.communal.data.authorization;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class EffectiveRoleService {

    // Resolution stays uncached so console changes apply to the next authorization decision.
    private static final String EFFECTIVE_ROLES = """
            with user_group_paths as (
                select coalesce(nullif(g.codepath, ''), '/' || g.id || '/') as path
                from brainid_group_member gm
                join brainid_groups g
                  on g.id = gm.groupid
                 and g.instid = gm.instid
                where gm.instid = ?
                  and gm.memberid = ?
                  and gm.type in ('USER', 'USER-DYNAMIC')
            ),
            user_group_ids as (
                select distinct segment as group_id
                from user_group_paths paths,
                     regexp_split_to_table(paths.path, '/') as segment
                where segment <> ''
            ),
            held_role_ids as (
                select roleid from brainid_user_grants
                where instid = ? and appid = ? and userid = ?
                union
                select roleid from brainid_project_grants
                where instid = ? and appid = ? and orgid = ?
                union
                select rm.roleid from brainid_role_member rm
                join brainid_roles r
                  on r.id = rm.roleid
                 and r.instid = rm.instid
                where rm.instid = ?
                  and rm.memberid = ?
                  and r.appid = ?
                  and rm.type in ('USER', 'USER-DYNAMIC')
                union
                select rm.roleid from brainid_role_member rm
                join brainid_roles r
                  on r.id = rm.roleid
                 and r.instid = rm.instid
                where rm.instid = ?
                  and r.appid = ?
                  and rm.type in ('GROUP', 'GROUP-DYNAMIC')
                  and rm.memberid in (select group_id from user_group_ids)
            ),
            held_role_paths as (
                select coalesce(nullif(r.codepath, ''), '/' || r.id || '/') as path
                from brainid_roles r
                join held_role_ids held on held.roleid = r.id
                where r.instid = ?
            )
            select distinct segment as roleid
            from held_role_paths paths,
                 regexp_split_to_table(paths.path, '/') as segment
            where segment <> ''
            """;

    private final JdbcTemplate jdbcTemplate;

    public EffectiveRoleService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Set<String> effectiveRoles(String instId, String appId, String userId, String orgId) {
        List<String> roles = jdbcTemplate.queryForList(EFFECTIVE_ROLES, String.class,
                instId, userId,
                instId, appId, userId,
                instId, appId, orgId,
                instId, userId, appId,
                instId, appId,
                instId);
        return new LinkedHashSet<>(roles);
    }
}