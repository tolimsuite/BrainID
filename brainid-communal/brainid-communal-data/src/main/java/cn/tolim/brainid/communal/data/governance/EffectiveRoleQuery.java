package cn.tolim.brainid.communal.data.governance;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Repository
public class EffectiveRoleQuery {

    // Grants are resolved per call so reviews and SoD checks see membership changes immediately.
    private static final String HOLDERS = """
            with user_group_paths as (
                select gm.memberid as userid,
                       coalesce(nullif(g.codepath, ''), '/' || g.id || '/') as path
                from brainid_group_member gm
                join brainid_groups g
                  on g.id = gm.groupid
                 and g.instid = gm.instid
                where gm.instid = ?
                  and gm.type in ('USER', 'USER-DYNAMIC')
            ),
            user_group_ids as (
                select distinct paths.userid, segment as group_id
                from user_group_paths paths,
                     regexp_split_to_table(paths.path, '/') as segment
                where segment <> ''
            ),
            granted_role_paths as (
                select rm.memberid as userid,
                       coalesce(nullif(r.codepath, ''), '/' || r.id || '/') as path
                from brainid_role_member rm
                join brainid_roles r
                  on r.id = rm.roleid
                 and r.instid = rm.instid
                where rm.instid = ?
                  and rm.type in ('USER', 'USER-DYNAMIC')
                union
                select grants.userid,
                       coalesce(nullif(r.codepath, ''), '/' || r.id || '/') as path
                from brainid_role_member rm
                join user_group_ids grants
                  on grants.group_id = rm.memberid
                join brainid_roles r
                  on r.id = rm.roleid
                 and r.instid = rm.instid
                where rm.instid = ?
                  and rm.type in ('GROUP', 'GROUP-DYNAMIC')
            ),
            effective_roles as (
                select distinct paths.userid, segment as roleid
                from granted_role_paths paths,
                     regexp_split_to_table(paths.path, '/') as segment
                where segment <> ''
            )
            select u.id as userid, u.username as username, u.displayname as displayname,
                   e.roleid as roleid
            from effective_roles e
            join brainid_userinfo u
              on u.id = e.userid
             and u.instid = ?
            join brainid_roles scope
              on scope.id = e.roleid
             and scope.instid = ?
            """;

    private static final String HOLDER_ORDER = " order by u.id, e.roleid";

    private static final String GRANT_SOURCES = """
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
            )
            select 'GROUP' as kind, g.id as sourceid, g.groupname as sourcename
            from brainid_role_member rm
            join user_group_ids granted_groups
              on granted_groups.group_id = rm.memberid
            join brainid_groups g
              on g.id = rm.memberid
             and g.instid = rm.instid
            where rm.instid = ?
              and rm.roleid = ?
              and rm.type in ('GROUP', 'GROUP-DYNAMIC')
            union
            select 'ROLE' as kind, r.id as sourceid, r.rolename as sourcename
            from brainid_role_member rm
            join brainid_roles r
              on r.id = rm.roleid
             and r.instid = rm.instid
            where rm.instid = ?
              and rm.memberid = ?
              and rm.type in ('USER', 'USER-DYNAMIC')
              and coalesce(nullif(r.codepath, ''), '/' || r.id || '/') like '%/' || ? || '/%'
            order by kind, sourcename
            """;

    private static final String REMOVE_DIRECT_MEMBER = """
            delete from brainid_role_member
            where instid = ?
              and memberid = ?
              and roleid = ?
              and type in ('USER', 'USER-DYNAMIC')
            """;

    private final JdbcTemplate jdbcTemplate;

    public EffectiveRoleQuery(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<EffectiveRoleHolder> holders(String instId) {
        List<HolderRow> rows = jdbcTemplate.query(HOLDERS + HOLDER_ORDER, rowMapper(),
                instId, instId, instId, instId, instId);
        return group(rows);
    }

    public List<EffectiveRoleHolder> holders(String instId, String appId, List<String> roleIds) {
        List<Object> arguments = new ArrayList<>(List.of(instId, instId, instId, instId, instId));
        StringBuilder sql = new StringBuilder(HOLDERS).append(" and scope.appid = ?");
        arguments.add(appId);
        if (!roleIds.isEmpty()) {
            sql.append(" and scope.id in (")
                    .append(String.join(", ", Collections.nCopies(roleIds.size(), "?")))
                    .append(")");
            arguments.addAll(roleIds);
        }
        sql.append(HOLDER_ORDER);
        List<HolderRow> rows = jdbcTemplate.query(sql.toString(), rowMapper(),
                arguments.toArray());
        return group(rows);
    }

    public List<RoleGrantSource> grantSources(String instId, String userId, String roleId) {
        return jdbcTemplate.query(GRANT_SOURCES,
                (resultSet, rowNumber) -> new RoleGrantSource(
                        RoleGrantSource.GrantSourceType.valueOf(resultSet.getString("kind")),
                        resultSet.getString("sourceid"),
                        resultSet.getString("sourcename")),
                instId, userId, instId, roleId, instId, userId, roleId);
    }

    public boolean removeDirectMember(String instId, String userId, String roleId) {
        return jdbcTemplate.update(REMOVE_DIRECT_MEMBER, instId, userId, roleId) > 0;
    }

    private static RowMapper<HolderRow> rowMapper() {
        return (resultSet, rowNumber) -> new HolderRow(
                resultSet.getString("userid"),
                resultSet.getString("username"),
                resultSet.getString("displayname"),
                resultSet.getString("roleid"));
    }

    static List<EffectiveRoleHolder> group(List<HolderRow> rows) {
        Map<String, HolderRow> users = new LinkedHashMap<>();
        Map<String, Set<String>> roles = new LinkedHashMap<>();
        for (HolderRow row : rows) {
            users.putIfAbsent(row.userId(), row);
            roles.computeIfAbsent(row.userId(), ignored -> new LinkedHashSet<>())
                    .add(row.roleId());
        }
        return users.values().stream()
                .map(row -> new EffectiveRoleHolder(row.userId(), row.username(),
                        row.displayName(), Set.copyOf(roles.get(row.userId()))))
                .toList();
    }

    record HolderRow(String userId, String username, String displayName, String roleId) {
    }
}