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
public class JdbcUserGrantRepository implements UserGrantRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS =
            "id, instid, userid, appid, orgid, roleid, createdby, createddate";

    private static final String INSERT_GRANT = """
            insert into brainid_user_grants
                (id, instid, userid, appid, orgid, roleid, createdby, createddate)
            values (?, ?, ?, ?, ?, ?, ?, current_timestamp)
            """;

    private static final String DELETE_GRANT =
            "delete from brainid_user_grants where instid = ? and id = ?";

    private final JdbcTemplate jdbcTemplate;

    public JdbcUserGrantRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<UserGrant> list(String instId, String userId, String appId,
                                int limit, int offset) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select " + COLUMNS + " from brainid_user_grants"
                + where(instId, userId, appId, arguments)
                + " order by createddate desc, id limit ? offset ?";
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql, mapper(), arguments.toArray());
    }

    @Override
    public long count(String instId, String userId, String appId) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select count(1) from brainid_user_grants"
                + where(instId, userId, appId, arguments);
        Long count = jdbcTemplate.queryForObject(sql, Long.class, arguments.toArray());
        return count == null ? 0L : count;
    }

    @Override
    public UserGrant findById(String instId, String id) {
        List<UserGrant> grants = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_user_grants where instid = ? and id = ?",
                mapper(), instId, id);
        return grants.isEmpty() ? null : grants.getFirst();
    }

    @Override
    public UserGrant insert(String instId, String userId, String appId, String orgId,
                            String roleId, String createdBy) {
        String id = ID_GENERATOR.generate();
        try {
            jdbcTemplate.update(INSERT_GRANT, id, instId, userId, appId, orgId, roleId,
                    createdBy);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("USER_GRANT_CONFLICT",
                    "A grant for this user, application and role already exists", exception);
        }
        return new UserGrant(id, instId, userId, appId, orgId, roleId, createdBy,
                Instant.now());
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(DELETE_GRANT, instId, id) > 0;
    }

    private static String where(String instId, String userId, String appId,
                                List<Object> arguments) {
        StringBuilder sql = new StringBuilder(" where instid = ?");
        arguments.add(instId);
        if (userId != null && !userId.isBlank()) {
            sql.append(" and userid = ?");
            arguments.add(userId);
        }
        if (appId != null && !appId.isBlank()) {
            sql.append(" and appid = ?");
            arguments.add(appId);
        }
        return sql.toString();
    }

    private static RowMapper<UserGrant> mapper() {
        return (resultSet, rowNumber) -> new UserGrant(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("userid"),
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