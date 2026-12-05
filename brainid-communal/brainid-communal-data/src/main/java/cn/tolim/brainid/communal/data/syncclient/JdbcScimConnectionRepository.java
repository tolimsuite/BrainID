package cn.tolim.brainid.communal.data.syncclient;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcScimConnectionRepository implements ScimConnectionRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS = "id, instid, name, endpoint, authmode, token, username,"
            + " password, enabled, lastrun, status, createdby, createddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcScimConnectionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<ScimConnection> page(String instId, int offset, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_scim_connections where instid = ?"
                        + " order by name, id limit ? offset ?",
                JdbcScimConnectionRepository::mapRow,
                instId,
                limit,
                offset);
    }

    @Override
    public List<ScimConnection> findEnabled(String instId) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_scim_connections"
                        + " where instid = ? and enabled <> 0 order by name, id",
                JdbcScimConnectionRepository::mapRow,
                instId);
    }

    @Override
    public long count(String instId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_scim_connections where instid = ?",
                Long.class,
                instId);
        return count == null ? 0L : count;
    }

    @Override
    public ScimConnection find(String instId, String id) {
        List<ScimConnection> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_scim_connections where instid = ? and id = ?",
                JdbcScimConnectionRepository::mapRow,
                instId,
                id);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    @Override
    public ScimConnection insert(ScimConnection connection) {
        String id = connection.id() == null || connection.id().isBlank()
                ? ID_GENERATOR.generate() : connection.id();
        Instant createdDate = connection.createdDate() == null
                ? Instant.now() : connection.createdDate();
        jdbcTemplate.update("""
                insert into brainid_scim_connections
                    (id, instid, name, endpoint, authmode, token, username, password,
                     enabled, lastrun, status, createdby, createddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id,
                connection.instId(),
                connection.name(),
                connection.endpoint(),
                connection.authMode().name(),
                connection.token(),
                connection.username(),
                connection.password(),
                connection.enabled() ? 1 : 0,
                timestamp(connection.lastRun()),
                connection.status(),
                connection.createdBy(),
                Timestamp.from(createdDate));
        return find(connection.instId(), id);
    }

    @Override
    public ScimConnection update(ScimConnection connection) {
        jdbcTemplate.update("""
                update brainid_scim_connections
                   set name = ?, endpoint = ?, authmode = ?, token = ?, username = ?,
                       password = ?, enabled = ?
                 where instid = ? and id = ?
                """,
                connection.name(),
                connection.endpoint(),
                connection.authMode().name(),
                connection.token(),
                connection.username(),
                connection.password(),
                connection.enabled() ? 1 : 0,
                connection.instId(),
                connection.id());
        return find(connection.instId(), connection.id());
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(
                "delete from brainid_scim_connections where instid = ? and id = ?",
                instId, id) > 0;
    }

    @Override
    public void markRun(String instId, String id, String status, Instant lastRun) {
        jdbcTemplate.update(
                "update brainid_scim_connections set status = ?, lastrun = ?"
                        + " where instid = ? and id = ?",
                status, Timestamp.from(lastRun), instId, id);
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static ScimConnection mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp lastRun = resultSet.getTimestamp("lastrun");
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new ScimConnection(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                resultSet.getString("endpoint"),
                ScimAuthMode.valueOf(resultSet.getString("authmode")),
                resultSet.getString("token"),
                resultSet.getString("username"),
                resultSet.getString("password"),
                resultSet.getInt("enabled") != 0,
                lastRun == null ? null : lastRun.toInstant(),
                resultSet.getString("status"),
                resultSet.getString("createdby"),
                createdDate == null ? null : createdDate.toInstant());
    }
}