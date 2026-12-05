package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcPolicyRepository implements PolicyRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String RULE_COLUMNS = """
            id, instid, ptype, v0, v1, v2, v3, v4, v5, conditionexpr, createdby, createddate
            """;

    private static final String FIND_BY_PTYPE = "select " + RULE_COLUMNS
            + " from brainid_policy where instid = ? and ptype = ? order by createddate, id";

    private static final String FIND_BY_ID = "select " + RULE_COLUMNS
            + " from brainid_policy where instid = ? and id = ?";

    private static final String INSERT_RULE = """
            insert into brainid_policy
                (id, instid, ptype, v0, v1, v2, v3, v4, v5, conditionexpr, createdby, createddate)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, current_timestamp)
            """;

    private static final String DELETE_RULE =
            "delete from brainid_policy where instid = ? and id = ?";

    private final JdbcTemplate jdbcTemplate;

    public JdbcPolicyRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<PolicyRule> findByPtype(String instId, String ptype) {
        return jdbcTemplate.query(FIND_BY_PTYPE, ruleMapper(), instId, ptype);
    }

    @Override
    public PolicyRule findById(String instId, String id) {
        List<PolicyRule> rules = jdbcTemplate.query(FIND_BY_ID, ruleMapper(), instId, id);
        return rules.isEmpty() ? null : rules.getFirst();
    }

    @Override
    public PolicyRule insert(String instId, PolicyDefinition definition, String createdBy) {
        String id = ID_GENERATOR.generate();
        // NULL effects are distinct in a unique constraint, so an omitted effect is stored as ''.
        String v4 = definition.v4() == null ? "" : definition.v4();
        String v5 = definition.v5() == null ? "" : definition.v5();
        try {
            jdbcTemplate.update(INSERT_RULE, id, instId, definition.ptype(), definition.v0(),
                    definition.v1(), definition.v2(), definition.v3(), v4, v5,
                    definition.conditionExpr(), createdBy);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("POLICY_RULE_CONFLICT",
                    "An identical policy rule already exists", exception);
        }
        return new PolicyRule(id, instId, definition.ptype(), definition.v0(),
                definition.v1(), definition.v2(), definition.v3(), v4, v5,
                definition.conditionExpr(), createdBy, Instant.now());
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(DELETE_RULE, instId, id) > 0;
    }

    private RowMapper<PolicyRule> ruleMapper() {
        return (resultSet, rowNumber) -> new PolicyRule(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("ptype"),
                resultSet.getString("v0"),
                resultSet.getString("v1"),
                resultSet.getString("v2"),
                resultSet.getString("v3"),
                resultSet.getString("v4"),
                resultSet.getString("v5"),
                resultSet.getString("conditionexpr"),
                resultSet.getString("createdby"),
                createdDate(resultSet));
    }

    private static Instant createdDate(ResultSet resultSet) throws java.sql.SQLException {
        Timestamp timestamp = resultSet.getTimestamp("createddate");
        return timestamp == null ? null : timestamp.toInstant();
    }
}
