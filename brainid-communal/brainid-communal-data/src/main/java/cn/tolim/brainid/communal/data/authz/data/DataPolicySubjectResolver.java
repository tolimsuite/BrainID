package cn.tolim.brainid.communal.data.authz.data;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Repository
public class DataPolicySubjectResolver {

    private final JdbcTemplate jdbcTemplate;

    public DataPolicySubjectResolver(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Set<String> findActiveRoleIds(String instId, String appId, String userId) {
        List<String> ids = jdbcTemplate.queryForList(
                """
                select role_row.id
                from brainid_roles role_row
                where role_row.instid = ?
                  and role_row.appid = ?
                  and role_row.status = 1
                  and role_row.rolecode = 'ROLE_ALL_USER'
                union
                select role_row.id
                from brainid_role_member member_row
                join brainid_roles role_row
                  on role_row.id = member_row.roleid
                 and role_row.instid = member_row.instid
                where member_row.instid = ?
                  and member_row.memberid = ?
                  and member_row.type in ('USER', 'USER-DYNAMIC')
                  and role_row.appid = ?
                  and role_row.status = 1
                """,
                String.class,
                instId, appId, instId, userId, appId);
        return new LinkedHashSet<>(ids);
    }

    public Set<String> findActiveGroupIds(String instId, String userId) {
        List<String> ids = jdbcTemplate.queryForList(
                """
                select group_row.id
                from brainid_groups group_row
                where group_row.instid = ?
                  and group_row.status = 1
                  and group_row.groupcode = 'ROLE_ALL_USER'
                union
                select group_row.id
                from brainid_group_member member_row
                join brainid_groups group_row
                  on group_row.id = member_row.groupid
                 and group_row.instid = member_row.instid
                where member_row.instid = ?
                  and member_row.memberid = ?
                  and member_row.type in ('USER', 'USER-DYNAMIC')
                  and group_row.status = 1
                """,
                String.class,
                instId, instId, userId);
        return new LinkedHashSet<>(ids);
    }

    public OrganizationPath findOrganization(String instId, String departmentId) {
        List<OrganizationPath> paths = jdbcTemplate.query(
                """
                select id, codepath
                from brainid_organizations
                where instid = ?
                  and id = ?
                """,
                (resultSet, rowNum) -> new OrganizationPath(
                        resultSet.getString("id"),
                        resultSet.getString("codepath")),
                instId, departmentId);
        return paths.isEmpty() ? null : paths.getFirst();
    }

    public List<String> findDescendantOrganizationIds(
            String instId,
            String codePath,
            int limit) {
        if (codePath == null || codePath.isBlank()) {
            throw new IllegalStateException(
                    "Organization codepath is required for DEPT_TREE");
        }
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be positive: " + limit);
        }
        String prefix = normalizeCodePath(codePath);
        if (prefix.isEmpty()) {
            throw new IllegalStateException(
                    "Organization codepath is required for DEPT_TREE");
        }
        List<String> ids = jdbcTemplate.queryForList(
                """
                select id
                from brainid_organizations
                where instid = ?
                  and (codepath = ?
                       or codepath like ? || '/%')
                order by codepath, id
                limit ?
                """,
                String.class,
                instId, prefix, prefix, limit + 1);
        if (ids.size() > limit) {
            throw new IllegalStateException(
                    "DEPT_TREE exceeds the maximum of " + limit + " organizations");
        }
        return List.copyOf(ids);
    }

    private static String normalizeCodePath(String codePath) {
        String prefix = codePath.strip();
        while (prefix.endsWith("/")) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        return prefix;
    }

    public record OrganizationPath(String id, String codePath) {
    }
}
