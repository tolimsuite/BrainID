package cn.tolim.brainid.communal.data.syncclient;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class JdbcScimDirectoryRepository implements ScimDirectoryRepository {

    private static final String USER_COLUMNS = "id, username, displayname, givenname, familyname,"
            + " email, workemail, mobile, workphonenumber, status";

    private static final String MEMBERSHIP_SELECT = """
            select gm.groupid, g.groupname, gm.memberid, u.username
              from brainid_group_member gm
              join brainid_groups g on g.id = gm.groupid and g.instid = gm.instid
              left join brainid_userinfo u on u.id = gm.memberid and u.instid = gm.instid
             where gm.instid = ?
               and gm.type = 'USER'
             order by gm.groupid, gm.memberid
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcScimDirectoryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<ScimUserSource> findUsers(String instId, Instant modifiedSince) {
        List<Membership> memberships = memberships(instId);
        Map<String, List<ScimGroupReference>> groupsByUser = new LinkedHashMap<>();
        for (Membership membership : memberships) {
            groupsByUser.computeIfAbsent(membership.userId(), ignored -> new ArrayList<>())
                    .add(new ScimGroupReference(membership.groupId(), membership.groupName()));
        }
        StringBuilder sql = new StringBuilder(
                "select " + USER_COLUMNS + " from brainid_userinfo where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        appendModifiedSince(sql, arguments, modifiedSince);
        sql.append(" order by id");
        return jdbcTemplate.query(sql.toString(), (resultSet, rowNumber) -> {
            String id = resultSet.getString("id");
            return new ScimUserSource(
                    id,
                    resultSet.getString("username"),
                    resultSet.getString("displayname"),
                    resultSet.getString("givenname"),
                    resultSet.getString("familyname"),
                    resultSet.getString("email"),
                    resultSet.getString("workemail"),
                    resultSet.getString("mobile"),
                    resultSet.getString("workphonenumber"),
                    resultSet.getInt("status"),
                    groupsByUser.getOrDefault(id, List.of()));
        }, arguments.toArray());
    }

    @Override
    public List<ScimGroupSource> findGroups(String instId, Instant modifiedSince) {
        List<Membership> memberships = memberships(instId);
        Map<String, List<ScimGroupMemberSource>> membersByGroup = new LinkedHashMap<>();
        for (Membership membership : memberships) {
            membersByGroup.computeIfAbsent(membership.groupId(), ignored -> new ArrayList<>())
                    .add(new ScimGroupMemberSource(membership.userId(), membership.userName()));
        }
        StringBuilder sql = new StringBuilder(
                "select id, groupname from brainid_groups where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        appendModifiedSince(sql, arguments, modifiedSince);
        sql.append(" order by id");
        return jdbcTemplate.query(sql.toString(), (resultSet, rowNumber) -> {
            String id = resultSet.getString("id");
            return new ScimGroupSource(
                    id,
                    resultSet.getString("groupname"),
                    membersByGroup.getOrDefault(id, List.of()));
        }, arguments.toArray());
    }

    private List<Membership> memberships(String instId) {
        return jdbcTemplate.query(MEMBERSHIP_SELECT, JdbcScimDirectoryRepository::mapMembership,
                instId);
    }

    private static void appendModifiedSince(StringBuilder sql, List<Object> arguments,
                                            Instant modifiedSince) {
        if (modifiedSince == null) {
            return;
        }
        sql.append(" and (modifieddate is null or modifieddate >= ? or createddate >= ?)");
        Timestamp since = Timestamp.from(modifiedSince);
        arguments.add(since);
        arguments.add(since);
    }

    private static Membership mapMembership(ResultSet resultSet, int rowNumber)
            throws SQLException {
        return new Membership(
                resultSet.getString("groupid"),
                resultSet.getString("groupname"),
                resultSet.getString("memberid"),
                resultSet.getString("username"));
    }

    private record Membership(String groupId, String groupName, String userId, String userName) {
    }
}