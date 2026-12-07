package cn.tolim.brainid.mgpt.quickaction;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcQuickActionStore implements QuickActionStore {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS = "id, instid, userid, label, description, icon, target,"
            + " type, sortindex, createdby, createddate, modifiedby, modifieddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcQuickActionStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<QuickAction> page(String instId, String userId, int limit, int offset) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_mgpt_quick_action"
                        + " where instid = ? and userid = ?"
                        + " order by sortindex, createddate limit ? offset ?",
                JdbcQuickActionStore::mapRow,
                instId,
                userId,
                limit,
                offset);
    }

    @Override
    public long count(String instId, String userId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_mgpt_quick_action"
                        + " where instid = ? and userid = ?",
                Long.class,
                instId,
                userId);
        return count == null ? 0L : count;
    }

    @Override
    public Optional<QuickAction> find(String id, String instId, String userId) {
        List<QuickAction> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_mgpt_quick_action"
                        + " where id = ? and instid = ? and userid = ?",
                JdbcQuickActionStore::mapRow,
                id,
                instId,
                userId);
        return rows.stream().findFirst();
    }

    @Override
    public int maxSortIndex(String instId, String userId) {
        Integer maximum = jdbcTemplate.queryForObject(
                "select max(sortindex) from brainid_mgpt_quick_action"
                        + " where instid = ? and userid = ?",
                Integer.class,
                instId,
                userId);
        return maximum == null ? -1 : maximum;
    }

    @Override
    public QuickAction insert(QuickAction action) {
        String id = action.id() == null || action.id().isBlank()
                ? ID_GENERATOR.generate() : action.id();
        Instant createdDate = action.createdDate() == null ? Instant.now() : action.createdDate();
        jdbcTemplate.update("""
                insert into brainid_mgpt_quick_action
                    (id, instid, userid, label, description, icon, target, type, sortindex,
                     createdby, createddate, modifiedby, modifieddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id,
                action.instId(),
                action.userId(),
                action.label(),
                action.description(),
                action.icon(),
                action.target(),
                action.type().name(),
                action.sortIndex(),
                action.createdBy(),
                Timestamp.from(createdDate),
                action.modifiedBy(),
                action.modifiedDate() == null ? null : Timestamp.from(action.modifiedDate()));
        return find(id, action.instId(), action.userId())
                .orElseThrow(() -> new IllegalStateException(
                        "Quick action was not persisted: " + id));
    }

    @Override
    public boolean update(QuickAction action) {
        int rows = jdbcTemplate.update("""
                update brainid_mgpt_quick_action
                   set label = ?,
                       description = ?,
                       icon = ?,
                       target = ?,
                       type = ?,
                       sortindex = ?,
                       modifiedby = ?,
                       modifieddate = ?
                 where id = ? and instid = ? and userid = ?
                """,
                action.label(),
                action.description(),
                action.icon(),
                action.target(),
                action.type().name(),
                action.sortIndex(),
                action.modifiedBy(),
                action.modifiedDate() == null ? null : Timestamp.from(action.modifiedDate()),
                action.id(),
                action.instId(),
                action.userId());
        return rows > 0;
    }

    @Override
    public boolean delete(String id, String instId, String userId) {
        return jdbcTemplate.update(
                "delete from brainid_mgpt_quick_action"
                        + " where id = ? and instid = ? and userid = ?",
                id,
                instId,
                userId) > 0;
    }

    private static QuickAction mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        Timestamp modifiedDate = resultSet.getTimestamp("modifieddate");
        return new QuickAction(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("userid"),
                resultSet.getString("label"),
                resultSet.getString("description"),
                resultSet.getString("icon"),
                resultSet.getString("target"),
                QuickActionType.valueOf(resultSet.getString("type")),
                resultSet.getInt("sortindex"),
                resultSet.getString("createdby"),
                createdDate == null ? null : createdDate.toInstant(),
                resultSet.getString("modifiedby"),
                modifiedDate == null ? null : modifiedDate.toInstant());
    }
}