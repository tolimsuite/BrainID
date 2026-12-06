package cn.tolim.brainid.sso.directory;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class DirectorySnapshotLoader {

    static final String USERS_SQL = """
            select username, displayname, familyname, givenname, email, mobile,
                   workphonenumber, employeenumber, jobtitle, department, organization, password,
                   status
            from brainid_userinfo
            where instid = ?
            """;

    static final String GROUPS_SQL = """
            select id, groupcode, groupname, description, category
            from brainid_groups
            where instid = ?
            """;

    static final String GROUP_MEMBERS_SQL = """
            select gm.groupid, u.username
            from brainid_group_member gm
            join brainid_userinfo u on u.id = gm.memberid and u.instid = gm.instid
            where gm.instid = ? and gm.type in ('USER', 'USER-DYNAMIC')
            """;

    static final String ORGANIZATIONS_SQL = """
            select orgcode, orgname, description, parentcode
            from brainid_organizations
            where instid = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public DirectorySnapshotLoader(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // The directory serves one institution, so every statement is scoped to its id.
    public DirectorySnapshot load(String instId) {
        Map<String, List<String>> membersByGroup = new HashMap<>();
        jdbcTemplate.query(GROUP_MEMBERS_SQL, (RowCallbackHandler) resultSet -> membersByGroup
                .computeIfAbsent(resultSet.getString("groupid"), key -> new ArrayList<>())
                .add(resultSet.getString("username")), instId);
        List<DirectoryGroup> groups = jdbcTemplate.query(GROUPS_SQL, (resultSet, rowNumber) ->
                new DirectoryGroup(
                        resultSet.getString("groupcode"),
                        resultSet.getString("groupname"),
                        resultSet.getString("description"),
                        membersByGroup.getOrDefault(resultSet.getString("id"), List.of()),
                        resultSet.getString("category")),
                instId);
        List<DirectoryUser> users = jdbcTemplate.query(USERS_SQL, (resultSet, rowNumber) ->
                new DirectoryUser(
                        resultSet.getString("username"),
                        resultSet.getString("displayname"),
                        resultSet.getString("familyname"),
                        resultSet.getString("givenname"),
                        resultSet.getString("email"),
                        resultSet.getString("mobile"),
                        resultSet.getString("workphonenumber"),
                        resultSet.getString("employeenumber"),
                        resultSet.getString("jobtitle"),
                        resultSet.getString("department"),
                        resultSet.getString("organization"),
                        resultSet.getString("password"),
                        resultSet.getInt("status")), instId);
        List<DirectoryOrganization> organizations = jdbcTemplate.query(ORGANIZATIONS_SQL,
                (resultSet, rowNumber) -> new DirectoryOrganization(
                        resultSet.getString("orgcode"),
                        resultSet.getString("orgname"),
                        resultSet.getString("description"),
                        resultSet.getString("parentcode")), instId);
        return new DirectorySnapshot(users, groups, organizations);
    }
}