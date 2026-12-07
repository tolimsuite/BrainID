package cn.tolim.brainid.communal.data.idm.usertag;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcUserTagStore implements UserTagStore {

    private static final String COLUMNS = "id, instid, name, color, status, createdby, createddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcUserTagStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<UserTag> page(String instId, String name, int offset, int limit) {
        if (name == null || name.isBlank()) {
            return jdbcTemplate.query(
                    "select " + COLUMNS + " from brainid_user_tags where instid = ?"
                            + " order by createddate desc, id desc limit ? offset ?",
                    JdbcUserTagStore::mapTag,
                    instId,
                    limit,
                    offset);
        }
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_user_tags"
                        + " where instid = ? and lower(name) like ?"
                        + " order by createddate desc, id desc limit ? offset ?",
                JdbcUserTagStore::mapTag,
                instId,
                "%" + name.trim().toLowerCase() + "%",
                limit,
                offset);
    }

    @Override
    public long count(String instId, String name) {
        if (name == null || name.isBlank()) {
            Long total = jdbcTemplate.queryForObject(
                    "select count(*) from brainid_user_tags where instid = ?",
                    Long.class,
                    instId);
            return total == null ? 0 : total;
        }
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from brainid_user_tags where instid = ? and lower(name) like ?",
                Long.class,
                instId,
                "%" + name.trim().toLowerCase() + "%");
        return total == null ? 0 : total;
    }

    @Override
    public UserTag findById(String id, String instId) {
        List<UserTag> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_user_tags where id = ? and instid = ?",
                JdbcUserTagStore::mapTag,
                id,
                instId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public UserTag findByName(String instId, String name) {
        List<UserTag> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_user_tags where instid = ? and name = ?",
                JdbcUserTagStore::mapTag,
                instId,
                name);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public void insert(UserTag tag) {
        jdbcTemplate.update("""
                insert into brainid_user_tags
                    (id, instid, name, color, status, createdby, createddate)
                values (?, ?, ?, ?, ?, ?, ?)
                """,
                tag.id(),
                tag.instId(),
                tag.name(),
                tag.color(),
                tag.status(),
                tag.createdBy(),
                Timestamp.from(tag.createdDate()));
    }

    @Override
    public boolean update(UserTag tag) {
        int updated = jdbcTemplate.update("""
                update brainid_user_tags
                   set name = ?, color = ?, status = ?
                 where id = ? and instid = ?
                """,
                tag.name(),
                tag.color(),
                tag.status(),
                tag.id(),
                tag.instId());
        return updated > 0;
    }

    @Override
    public boolean delete(String id, String instId) {
        jdbcTemplate.update(
                "delete from brainid_user_tag_assign where tagid = ? and instid = ?",
                id,
                instId);
        int deleted = jdbcTemplate.update(
                "delete from brainid_user_tags where id = ? and instid = ?",
                id,
                instId);
        return deleted > 0;
    }

    @Override
    public boolean existsAssignment(String instId, String userId, String tagId) {
        Boolean exists = jdbcTemplate.queryForObject("""
                select exists (
                    select 1
                    from brainid_user_tag_assign
                    where instid = ? and userid = ? and tagid = ?
                )
                """,
                Boolean.class,
                instId,
                userId,
                tagId);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public void assign(UserTagAssignment assignment) {
        jdbcTemplate.update("""
                insert into brainid_user_tag_assign
                    (id, instid, userid, tagid, createdby, createddate)
                values (?, ?, ?, ?, ?, ?)
                """,
                assignment.id(),
                assignment.instId(),
                assignment.userId(),
                assignment.tagId(),
                assignment.createdBy(),
                Timestamp.from(assignment.createdDate()));
    }

    @Override
    public boolean unassign(String instId, String userId, String tagId) {
        int deleted = jdbcTemplate.update("""
                delete from brainid_user_tag_assign
                 where instid = ? and userid = ? and tagid = ?
                """,
                instId,
                userId,
                tagId);
        return deleted > 0;
    }

    @Override
    public List<UserTag> tagsOfUser(String instId, String userId) {
        return jdbcTemplate.query("""
                select t.id, t.instid, t.name, t.color, t.status, t.createdby, t.createddate
                from brainid_user_tags t
                join brainid_user_tag_assign a
                  on a.tagid = t.id and a.instid = t.instid
                where a.instid = ? and a.userid = ?
                order by t.name, t.id
                """,
                JdbcUserTagStore::mapTag,
                instId,
                userId);
    }

    @Override
    public List<String> userIdsByTag(String instId, String tagId) {
        return jdbcTemplate.query(
                "select userid from brainid_user_tag_assign where instid = ? and tagid = ?",
                (rs, rowNum) -> rs.getString("userid"),
                instId,
                tagId);
    }

    private static UserTag mapTag(ResultSet rs, int rowNum) throws SQLException {
        return new UserTag(
                rs.getString("id"),
                rs.getString("instid"),
                rs.getString("name"),
                rs.getString("color"),
                rs.getInt("status"),
                rs.getString("createdby"),
                instant(rs.getTimestamp("createddate")));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}