package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Repository
public class JdbcActionRepository implements ActionRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String ACTION_COLUMNS = """
            id, instid, appid, name, hooktype, expression, enabled, sortindex, endpoint, secret,
            createdby, createddate
            """;

    private static final String FIND_BY_ID = "select " + ACTION_COLUMNS
            + " from brainid_actions where instid = ? and id = ?";

    private static final String FIND_ENABLED = "select " + ACTION_COLUMNS
            + " from brainid_actions where instid = ? and hooktype = ? and enabled = 1"
            + " order by sortindex, createddate, id";

    private static final String INSERT_ACTION = """
            insert into brainid_actions
                (id, instid, appid, name, hooktype, expression, enabled, sortindex, endpoint, secret,
                 createdby, createddate)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, current_timestamp)
            """;

    // A null secret keeps the stored one so callers can rotate it without echoing it back.
    private static final String UPDATE_ACTION = """
            update brainid_actions
               set appid = ?, name = ?, hooktype = ?, expression = ?, enabled = ?, sortindex = ?,
                   endpoint = ?, secret = coalesce(?, secret)
             where instid = ? and id = ?
            """;

    private static final String DELETE_ACTION =
            "delete from brainid_actions where instid = ? and id = ?";

    private final JdbcTemplate jdbcTemplate;

    public JdbcActionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<ActionDefinition> findAll(String instId, String appId, String hookType,
                                          Boolean enabled) {
        StringBuilder sql = new StringBuilder("select " + ACTION_COLUMNS
                + " from brainid_actions where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        if (appId != null) {
            sql.append(" and appid = ?");
            arguments.add(appId);
        }
        if (hookType != null) {
            sql.append(" and hooktype = ?");
            arguments.add(hookType);
        }
        if (enabled != null) {
            sql.append(" and enabled = ?");
            arguments.add(enabled ? 1 : 0);
        }
        sql.append(" order by sortindex, createddate, id");
        return jdbcTemplate.query(sql.toString(), actionMapper(), arguments.toArray());
    }

    @Override
    public List<ActionDefinition> findEnabled(String instId, String hookType) {
        return jdbcTemplate.query(FIND_ENABLED, actionMapper(), instId, hookType);
    }

    @Override
    public ActionDefinition findById(String instId, String id) {
        List<ActionDefinition> actions = jdbcTemplate.query(FIND_BY_ID, actionMapper(), instId, id);
        return actions.isEmpty() ? null : actions.getFirst();
    }

    @Override
    public ActionDefinition insert(String instId, ActionDraft draft, String createdBy) {
        String id = ID_GENERATOR.generate();
        try {
            jdbcTemplate.update(INSERT_ACTION, id, instId, draft.appId(), draft.name(),
                    draft.hookType(), draft.expression(), draft.enabled() ? 1 : 0,
                    draft.sortIndex(), draft.endpoint(), draft.secret(), createdBy);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("ACTION_CONFLICT",
                    "An action with the same name already exists for this scope: "
                            + draft.name(), exception);
        }
        return findById(instId, id);
    }

    @Override
    public ActionDefinition update(String instId, String id, ActionDraft draft) {
        int updated;
        try {
            updated = jdbcTemplate.update(UPDATE_ACTION, draft.appId(), draft.name(),
                    draft.hookType(), draft.expression(), draft.enabled() ? 1 : 0,
                    draft.sortIndex(), draft.endpoint(), draft.secret(), instId, id);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("ACTION_CONFLICT",
                    "An action with the same name already exists for this scope: "
                            + draft.name(), exception);
        }
        return updated == 0 ? null : findById(instId, id);
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(DELETE_ACTION, instId, id) > 0;
    }

    private RowMapper<ActionDefinition> actionMapper() {
        return (resultSet, rowNumber) -> new ActionDefinition(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("appid"),
                resultSet.getString("name"),
                resultSet.getString("hooktype"),
                resultSet.getString("expression"),
                resultSet.getInt("enabled") == 1,
                resultSet.getInt("sortindex"),
                resultSet.getString("endpoint"),
                resultSet.getString("secret"),
                resultSet.getString("createdby"),
                createdDate(resultSet));
    }

    private static Instant createdDate(ResultSet resultSet) throws SQLException {
        Timestamp timestamp = resultSet.getTimestamp("createddate");
        return timestamp == null ? null : timestamp.toInstant();
    }
}