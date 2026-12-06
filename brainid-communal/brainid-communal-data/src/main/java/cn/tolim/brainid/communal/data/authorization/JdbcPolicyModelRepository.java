package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcPolicyModelRepository implements PolicyModelRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS = """
            id, instid, name, modeltext, status, isdefault, createdby, createddate,
            modifiedby, modifieddate
            """;

    private static final String LIST = "select " + COLUMNS
            + " from brainid_policy_models where instid = ?"
            + " order by createddate, id limit ? offset ?";

    private static final String COUNT =
            "select count(1) from brainid_policy_models where instid = ?";

    private static final String FIND_BY_ID = "select " + COLUMNS
            + " from brainid_policy_models where instid = ? and id = ?";

    private static final String FIND_DEFAULT = "select " + COLUMNS
            + " from brainid_policy_models where instid = ? and isdefault = 1";

    private static final String FIND_ENABLED_DEFAULT = FIND_DEFAULT + " and status = 1";

    private static final String INSERT_MODEL = """
            insert into brainid_policy_models
                (id, instid, name, modeltext, status, isdefault, createdby, createddate)
            values (?, ?, ?, ?, ?, ?, ?, current_timestamp)
            """;

    private static final String UPDATE_MODEL = """
            update brainid_policy_models
                set name = ?, modeltext = ?, status = ?, isdefault = ?, modifiedby = ?,
                    modifieddate = current_timestamp
            where instid = ? and id = ?
            """;

    private static final String DELETE_MODEL =
            "delete from brainid_policy_models where instid = ? and id = ?";

    private final JdbcTemplate jdbcTemplate;

    public JdbcPolicyModelRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<PolicyModel> list(String instId, int limit, int offset) {
        return jdbcTemplate.query(LIST, mapper(), instId, limit, offset);
    }

    @Override
    public long count(String instId) {
        Long count = jdbcTemplate.queryForObject(COUNT, Long.class, instId);
        return count == null ? 0L : count;
    }

    @Override
    public PolicyModel findById(String instId, String id) {
        List<PolicyModel> models = jdbcTemplate.query(FIND_BY_ID, mapper(), instId, id);
        return models.isEmpty() ? null : models.getFirst();
    }

    @Override
    public PolicyModel findDefault(String instId) {
        List<PolicyModel> models = jdbcTemplate.query(FIND_DEFAULT, mapper(), instId);
        return models.isEmpty() ? null : models.getFirst();
    }

    @Override
    public PolicyModel findEnabledDefault(String instId) {
        List<PolicyModel> models = jdbcTemplate.query(FIND_ENABLED_DEFAULT, mapper(), instId);
        return models.isEmpty() ? null : models.getFirst();
    }

    @Override
    public PolicyModel insert(String instId, String name, String modelText, int status,
                              boolean isDefault, String createdBy) {
        String id = ID_GENERATOR.generate();
        try {
            jdbcTemplate.update(INSERT_MODEL, id, instId, name, modelText, status,
                    defaultFlag(isDefault), createdBy);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("POLICY_MODEL_CONFLICT",
                    "A policy model with the name or default flag already exists"
                            + " in this institution: " + name, exception);
        }
        return new PolicyModel(id, instId, name, modelText, status, isDefault, createdBy,
                Instant.now(), null, null);
    }

    @Override
    public boolean update(String instId, String id, String name, String modelText, int status,
                          boolean isDefault, String modifiedBy) {
        try {
            return jdbcTemplate.update(UPDATE_MODEL, name, modelText, status,
                    defaultFlag(isDefault), modifiedBy, instId, id) > 0;
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("POLICY_MODEL_CONFLICT",
                    "A policy model with the name or default flag already exists"
                            + " in this institution: " + name, exception);
        }
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(DELETE_MODEL, instId, id) > 0;
    }

    private static int defaultFlag(boolean isDefault) {
        return isDefault ? 1 : 0;
    }

    private static RowMapper<PolicyModel> mapper() {
        return (resultSet, rowNumber) -> new PolicyModel(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                resultSet.getString("modeltext"),
                resultSet.getInt("status"),
                resultSet.getInt("isdefault") == 1,
                resultSet.getString("createdby"),
                toInstant(resultSet.getTimestamp("createddate")),
                resultSet.getString("modifiedby"),
                toInstant(resultSet.getTimestamp("modifieddate")));
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}