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
import java.util.ArrayList;
import java.util.List;

@Repository
public class JdbcProjectGrantRepository implements ProjectGrantRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS = "id, instid, appid, orgid, roleid, createdby, createddate";

    private static final String INSERT_GRANT = """
            insert into brainid_project_grants
                (id, instid, appid, orgid, roleid, createdby, createddate)
            values (?, ?, ?, ?, ?, ?, current_timestamp)
            """;

    private static final String DELETE_GRANT =
            "delete from brainid_project_grants where instid = ? and id = ?";

    private final JdbcTemplate jdbcTemplate;

    public JdbcProjectGrantRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<ProjectGrant> list(String instId, String appId, String orgId,
                                   int limit, int offset) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select " + COLUMNS + " from brainid_project_grants"
                + where(instId, appId, orgId, arguments)
                + " order by createddate desc, id limit ? offset ?";
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql, mapper(), arguments.toArray());
    }

    @Override
    public long count(String instId, String appId, String orgId) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select count(1) from brainid_project_grants"
                + where(instId, appId, orgId, arguments);
        Long count = jdbcTemplate.queryForObject(sql, Long.class, arguments.toArray());
        return count == null ? 0L : count;
    }

    @Override
    public ProjectGrant findById(String instId, String id) {
        List<ProjectGrant> grants = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_project_grants where instid = ? and id = ?",
                mapper(), instId, id);
        return grants.isEmpty() ? null : grants.getFirst();
    }

    @Override
    public ProjectGrant insert(String instId, String appId, String orgId, String roleId,
                               String createdBy) {
        String id = ID_GENERATOR.generate();
        try {
            jdbcTemplate.update(INSERT_GRANT, id, instId, appId, orgId, roleId, createdBy);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("PROJECT_GRANT_CONFLICT",
                    "A grant for this application, organization and role already exists",
                    exception);
        }
        return new ProjectGrant(id, instId, appId, orgId, roleId, createdBy, Instant.now());
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(DELETE_GRANT, instId, id) > 0;
    }

    private static String where(String instId, String appId, String orgId,
                                List<Object> arguments) {
        StringBuilder sql = new StringBuilder(" where instid = ?");
        arguments.add(instId);
        if (appId != null && !appId.isBlank()) {
            sql.append(" and appid = ?");
            arguments.add(appId);
        }
        if (orgId != null && !orgId.isBlank()) {
            sql.append(" and orgid = ?");
            arguments.add(orgId);
        }
        return sql.toString();
    }

    private static RowMapper<ProjectGrant> mapper() {
        return (resultSet, rowNumber) -> new ProjectGrant(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("appid"),
                resultSet.getString("orgid"),
                resultSet.getString("roleid"),
                resultSet.getString("createdby"),
                createdDate(resultSet));
    }

    private static Instant createdDate(ResultSet resultSet) throws java.sql.SQLException {
        Timestamp timestamp = resultSet.getTimestamp("createddate");
        return timestamp == null ? null : timestamp.toInstant();
    }
}