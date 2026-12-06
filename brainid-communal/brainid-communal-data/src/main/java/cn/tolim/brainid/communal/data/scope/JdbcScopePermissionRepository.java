package cn.tolim.brainid.communal.data.scope;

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
import java.util.Collection;
import java.util.List;
import java.util.StringJoiner;

@Repository
public class JdbcScopePermissionRepository implements ScopePermissionRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS =
            "id, instid, appid, scope, resourceid, permissioncode, createdby, createddate";

    private static final String INSERT_MAPPING = """
            insert into brainid_scope_permissions
                (id, instid, appid, scope, resourceid, permissioncode, createdby, createddate)
            values (?, ?, ?, ?, ?, ?, ?, current_timestamp)
            """;

    private static final String DELETE_MAPPING =
            "delete from brainid_scope_permissions where instid = ? and id = ?";

    private static final String DELETE_SCOPE_MAPPINGS =
            "delete from brainid_scope_permissions where instid = ? and appid = ? and scope = ?";

    private final JdbcTemplate jdbcTemplate;

    public JdbcScopePermissionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<ScopePermission> list(String instId, String appId, String scope,
                                      int limit, int offset) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select " + COLUMNS + " from brainid_scope_permissions"
                + where(instId, appId, scope, arguments)
                + " order by scope, permissioncode, id limit ? offset ?";
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql, mapper(), arguments.toArray());
    }

    @Override
    public long count(String instId, String appId, String scope) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select count(1) from brainid_scope_permissions"
                + where(instId, appId, scope, arguments);
        Long count = jdbcTemplate.queryForObject(sql, Long.class, arguments.toArray());
        return count == null ? 0L : count;
    }

    @Override
    public ScopePermission findById(String instId, String id) {
        List<ScopePermission> mappings = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_scope_permissions where instid = ? and id = ?",
                mapper(), instId, id);
        return mappings.isEmpty() ? null : mappings.getFirst();
    }

    @Override
    public List<ScopePermission> findByAppAndScopes(String instId, String appId,
                                                    Collection<String> scopes) {
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        arguments.add(appId);
        StringJoiner placeholders = new StringJoiner(", ");
        for (String scope : scopes) {
            placeholders.add("?");
            arguments.add(scope);
        }
        String sql = "select " + COLUMNS + " from brainid_scope_permissions"
                + " where instid = ? and appid = ? and scope in (" + placeholders + ")"
                + " order by permissioncode, id";
        return jdbcTemplate.query(sql, mapper(), arguments.toArray());
    }

    @Override
    public ScopePermission insert(String instId, String appId, String scope, String resourceId,
                                  String permissionCode, String createdBy) {
        String id = ID_GENERATOR.generate();
        try {
            jdbcTemplate.update(INSERT_MAPPING, id, instId, appId, scope, resourceId,
                    permissionCode, createdBy);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("SCOPE_PERMISSION_CONFLICT",
                    "The scope mapping already exists: " + scope + " -> " + permissionCode,
                    exception);
        }
        return new ScopePermission(id, instId, appId, scope, resourceId, permissionCode,
                createdBy, Instant.now());
    }

    @Override
    public int deleteByAppAndScope(String instId, String appId, String scope) {
        return jdbcTemplate.update(DELETE_SCOPE_MAPPINGS, instId, appId, scope);
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(DELETE_MAPPING, instId, id) > 0;
    }

    private static String where(String instId, String appId, String scope,
                                List<Object> arguments) {
        StringBuilder sql = new StringBuilder(" where instid = ?");
        arguments.add(instId);
        if (appId != null && !appId.isBlank()) {
            sql.append(" and appid = ?");
            arguments.add(appId);
        }
        if (scope != null && !scope.isBlank()) {
            sql.append(" and scope = ?");
            arguments.add(scope);
        }
        return sql.toString();
    }

    private static RowMapper<ScopePermission> mapper() {
        return (resultSet, rowNumber) -> new ScopePermission(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("appid"),
                resultSet.getString("scope"),
                resultSet.getString("resourceid"),
                resultSet.getString("permissioncode"),
                resultSet.getString("createdby"),
                createdDate(resultSet));
    }

    private static Instant createdDate(ResultSet resultSet) throws java.sql.SQLException {
        Timestamp timestamp = resultSet.getTimestamp("createddate");
        return timestamp == null ? null : timestamp.toInstant();
    }
}