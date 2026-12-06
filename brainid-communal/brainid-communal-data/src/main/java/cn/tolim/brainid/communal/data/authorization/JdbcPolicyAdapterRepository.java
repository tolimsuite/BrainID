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
public class JdbcPolicyAdapterRepository implements PolicyAdapterRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS =
            "id, instid, name, type, tablename, status, createdby, createddate";

    private static final String LIST = "select " + COLUMNS
            + " from brainid_policy_adapters where instid = ?"
            + " order by createddate, id limit ? offset ?";

    private static final String COUNT =
            "select count(1) from brainid_policy_adapters where instid = ?";

    private static final String FIND_BY_ID = "select " + COLUMNS
            + " from brainid_policy_adapters where instid = ? and id = ?";

    private static final String INSERT_ADAPTER = """
            insert into brainid_policy_adapters
                (id, instid, name, type, tablename, status, createdby, createddate)
            values (?, ?, ?, ?, ?, ?, ?, current_timestamp)
            """;

    private static final String UPDATE_ADAPTER = """
            update brainid_policy_adapters
                set name = ?, type = ?, tablename = ?, status = ?
            where instid = ? and id = ?
            """;

    private static final String DELETE_ADAPTER =
            "delete from brainid_policy_adapters where instid = ? and id = ?";

    private final JdbcTemplate jdbcTemplate;

    public JdbcPolicyAdapterRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<PolicyAdapter> list(String instId, int limit, int offset) {
        return jdbcTemplate.query(LIST, mapper(), instId, limit, offset);
    }

    @Override
    public long count(String instId) {
        Long count = jdbcTemplate.queryForObject(COUNT, Long.class, instId);
        return count == null ? 0L : count;
    }

    @Override
    public PolicyAdapter findById(String instId, String id) {
        List<PolicyAdapter> adapters = jdbcTemplate.query(FIND_BY_ID, mapper(), instId, id);
        return adapters.isEmpty() ? null : adapters.getFirst();
    }

    @Override
    public PolicyAdapter insert(String instId, String name, String type, String tableName,
                                int status, String createdBy) {
        String id = ID_GENERATOR.generate();
        try {
            jdbcTemplate.update(INSERT_ADAPTER, id, instId, name, type, tableName, status,
                    createdBy);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("POLICY_ADAPTER_CONFLICT",
                    "A policy adapter with the name already exists in this institution: "
                            + name, exception);
        }
        return new PolicyAdapter(id, instId, name, type, tableName, status, createdBy,
                Instant.now());
    }

    @Override
    public boolean update(String instId, String id, String name, String type, String tableName,
                          int status) {
        try {
            return jdbcTemplate.update(UPDATE_ADAPTER, name, type, tableName, status, instId,
                    id) > 0;
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("POLICY_ADAPTER_CONFLICT",
                    "A policy adapter with the name already exists in this institution: "
                            + name, exception);
        }
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(DELETE_ADAPTER, instId, id) > 0;
    }

    private static RowMapper<PolicyAdapter> mapper() {
        return (resultSet, rowNumber) -> new PolicyAdapter(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                resultSet.getString("type"),
                resultSet.getString("tablename"),
                resultSet.getInt("status"),
                resultSet.getString("createdby"),
                toInstant(resultSet.getTimestamp("createddate")));
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}