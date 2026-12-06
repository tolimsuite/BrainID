package cn.tolim.brainid.communal.data.idm.userops;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class JdbcUserMergeRepository implements UserMergeRepository {

    private static final String SOCIAL_SELECT_CONFLICTS = """
            select s.provider
              from brainid_socials_associate s
             where s.instid = ? and s.userid = ?
               and exists (select 1
                             from brainid_socials_associate t
                            where t.instid = s.instid and t.userid = ? and t.provider = s.provider)
            """;

    private static final String SOCIAL_DELETE_CONFLICTS = """
            delete from brainid_socials_associate s
             where s.instid = ? and s.userid = ?
               and exists (select 1
                             from brainid_socials_associate t
                            where t.instid = s.instid and t.userid = ? and t.provider = s.provider)
            """;

    private static final String SOCIAL_MOVE = """
            update brainid_socials_associate
               set userid = ?, username = ?, updateddate = CURRENT_TIMESTAMP
             where instid = ? and userid = ?
            """;

    private static final String PASSKEY_MOVE = """
            update brainid_user_passkeys
               set user_id = ?
             where inst_id = ? and user_id = ?
            """;

    private static final String ROLE_CONFLICT_COUNT = """
            select count(*)
              from brainid_role_member s
             where s.instid = ? and s.memberid = ?
               and exists (select 1
                             from brainid_role_member t
                            where t.instid = s.instid and t.memberid = ?
                              and t.roleid = s.roleid and t.type = s.type)
            """;

    private static final String ROLE_DELETE_CONFLICTS = """
            delete from brainid_role_member s
             where s.instid = ? and s.memberid = ?
               and exists (select 1
                             from brainid_role_member t
                            where t.instid = s.instid and t.memberid = ?
                              and t.roleid = s.roleid and t.type = s.type)
            """;

    private static final String ROLE_MOVE = """
            update brainid_role_member
               set memberid = ?
             where instid = ? and memberid = ?
            """;

    private static final String GROUP_CONFLICT_COUNT = """
            select count(*)
              from brainid_group_member s
             where s.instid = ? and s.memberid = ?
               and exists (select 1
                             from brainid_group_member t
                            where t.instid = s.instid and t.memberid = ?
                              and t.groupid = s.groupid and t.type = s.type)
            """;

    private static final String GROUP_DELETE_CONFLICTS = """
            delete from brainid_group_member s
             where s.instid = ? and s.memberid = ?
               and exists (select 1
                             from brainid_group_member t
                            where t.instid = s.instid and t.memberid = ?
                              and t.groupid = s.groupid and t.type = s.type)
            """;

    private static final String GROUP_MOVE = """
            update brainid_group_member
               set memberid = ?
             where instid = ? and memberid = ?
            """;

    private static final String TAG_CONFLICT_COUNT = """
            select count(*)
              from brainid_user_tag_assign s
             where s.instid = ? and s.userid = ?
               and exists (select 1
                             from brainid_user_tag_assign t
                            where t.instid = s.instid and t.userid = ? and t.tagid = s.tagid)
            """;

    private static final String TAG_DELETE_CONFLICTS = """
            delete from brainid_user_tag_assign s
             where s.instid = ? and s.userid = ?
               and exists (select 1
                             from brainid_user_tag_assign t
                            where t.instid = s.instid and t.userid = ? and t.tagid = s.tagid)
            """;

    private static final String TAG_MOVE = """
            update brainid_user_tag_assign
               set userid = ?
             where instid = ? and userid = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcUserMergeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public UserMergeResult merge(String instId, String sourceUserId, String targetUserId,
                                 String targetUsername) {
        List<String> socialConflicts = jdbcTemplate.query(
                SOCIAL_SELECT_CONFLICTS,
                (resultSet, rowNum) -> resultSet.getString("provider"),
                instId,
                sourceUserId,
                targetUserId);
        jdbcTemplate.update(SOCIAL_DELETE_CONFLICTS, instId, sourceUserId, targetUserId);
        int socialMoved = jdbcTemplate.update(SOCIAL_MOVE,
                targetUserId, targetUsername, instId, sourceUserId);

        int passkeysMoved = jdbcTemplate.update(PASSKEY_MOVE,
                targetUserId, instId, sourceUserId);

        int roleConflicts = count(ROLE_CONFLICT_COUNT, instId, sourceUserId, targetUserId);
        jdbcTemplate.update(ROLE_DELETE_CONFLICTS, instId, sourceUserId, targetUserId);
        int rolesMoved = jdbcTemplate.update(ROLE_MOVE, targetUserId, instId, sourceUserId);

        int groupConflicts = count(GROUP_CONFLICT_COUNT, instId, sourceUserId, targetUserId);
        jdbcTemplate.update(GROUP_DELETE_CONFLICTS, instId, sourceUserId, targetUserId);
        int groupsMoved = jdbcTemplate.update(GROUP_MOVE, targetUserId, instId, sourceUserId);

        int tagConflicts = count(TAG_CONFLICT_COUNT, instId, sourceUserId, targetUserId);
        jdbcTemplate.update(TAG_DELETE_CONFLICTS, instId, sourceUserId, targetUserId);
        int tagsMoved = jdbcTemplate.update(TAG_MOVE, targetUserId, instId, sourceUserId);

        return new UserMergeResult(socialConflicts, socialMoved, passkeysMoved, rolesMoved,
                roleConflicts, groupsMoved, groupConflicts, tagsMoved, tagConflicts);
    }

    private int count(String sql, Object... arguments) {
        Long count = jdbcTemplate.queryForObject(sql, Long.class, arguments);
        return count == null ? 0 : count.intValue();
    }
}