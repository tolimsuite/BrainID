package cn.tolim.brainid.communal.data.permissions;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

public final class RoleGrantQuery {

    // Group grants and role ancestors are resolved per call so membership changes apply immediately.
    private static final String GRANTED_ROLES = """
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
            member_role_ids as (
                select rm.roleid
                from brainid_role_member rm
                where rm.instid = ?
                  and rm.memberid = ?
                  and rm.type in ('USER', 'USER-DYNAMIC')
                union
                select rm.roleid
                from brainid_role_member rm
                where rm.instid = ?
                  and rm.type in ('GROUP', 'GROUP-DYNAMIC')
                  and rm.memberid in (select group_id from user_group_ids)
            ),
            member_role_paths as (
                select coalesce(nullif(r.codepath, ''), '/' || r.id || '/') as path
                from brainid_roles r
                join member_role_ids member on member.roleid = r.id
                where r.instid = ?
            )
            select r.id, r.rolecode
            from brainid_roles r
            where r.instid = ?
              and r.id in (
                  select segment
                  from member_role_paths paths,
                       regexp_split_to_table(paths.path, '/') as segment
                  where segment <> ''
              )
            """;

    private RoleGrantQuery() {
    }

    public static List<RoleGrant> grantedRoles(JdbcTemplate jdbcTemplate, String instId,
                                               String userId) {
        return jdbcTemplate.query(GRANTED_ROLES,
                (resultSet, rowNumber) -> new RoleGrant(
                        resultSet.getString("id"), resultSet.getString("rolecode")),
                instId, userId, instId, userId, instId, instId, instId);
    }

    public record RoleGrant(String id, String roleCode) {
    }
}