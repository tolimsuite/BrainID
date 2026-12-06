package cn.tolim.brainid.communal.protocol.oauth20.assertion;

import cn.tolim.brainid.communal.core.error.ConflictException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcOAuthClientKeyRepository implements OAuthClientKeyRepository {

    private static final String SELECT_COLUMNS = "select id, instid, clientid, kid, alg, publickey, status, "
            + "createddate, modifieddate from brainid_oauth_client_keys";

    private static final RowMapper<OAuthClientKey> ROW_MAPPER = JdbcOAuthClientKeyRepository::mapRow;

    private final JdbcTemplate jdbcTemplate;

    public JdbcOAuthClientKeyRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<OAuthClientKey> listActive(String instId, String clientId) {
        return jdbcTemplate.query(SELECT_COLUMNS + " where instid = ? and clientid = ? and status = ? "
                        + "order by createddate",
                ROW_MAPPER, instId, clientId, OAuthClientKeyStatus.ACTIVE.name());
    }

    @Override
    public List<OAuthClientKey> page(String instId, String clientId, int offset, int limit) {
        return jdbcTemplate.query(SELECT_COLUMNS + " where instid = ? and clientid = ? "
                        + "order by createddate desc limit ? offset ?",
                ROW_MAPPER, instId, clientId, limit, offset);
    }

    @Override
    public long count(String instId, String clientId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_oauth_client_keys where instid = ? and clientid = ?",
                Long.class, instId, clientId);
        return count == null ? 0 : count;
    }

    @Override
    public Optional<OAuthClientKey> find(String instId, String clientId, String id) {
        List<OAuthClientKey> rows = jdbcTemplate.query(
                SELECT_COLUMNS + " where instid = ? and clientid = ? and id = ?",
                ROW_MAPPER, instId, clientId, id);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    @Override
    public void insert(OAuthClientKey key) {
        try {
            jdbcTemplate.update("insert into brainid_oauth_client_keys (id, instid, clientid, kid, alg, "
                            + "publickey, status, createddate, modifieddate) values (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    key.id(),
                    key.instId(),
                    key.clientId(),
                    key.kid(),
                    key.alg(),
                    key.publicKey(),
                    key.status().name(),
                    Timestamp.from(key.createdDate()),
                    toTimestamp(key.modifiedDate()));
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("CLIENT_KEY_EXISTS",
                    "A client key with kid " + key.kid() + " already exists", exception);
        }
    }

    @Override
    public boolean updateStatus(String instId, String clientId, String id,
                                OAuthClientKeyStatus status, Instant modifiedDate) {
        return jdbcTemplate.update("update brainid_oauth_client_keys set status = ?, modifieddate = ? "
                        + "where instid = ? and clientid = ? and id = ?",
                status.name(), Timestamp.from(modifiedDate), instId, clientId, id) == 1;
    }

    @Override
    public boolean delete(String instId, String clientId, String id) {
        return jdbcTemplate.update(
                "delete from brainid_oauth_client_keys where instid = ? and clientid = ? and id = ?",
                instId, clientId, id) == 1;
    }

    private static Timestamp toTimestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static OAuthClientKey mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new OAuthClientKey(
                rs.getString("id"),
                rs.getString("instid"),
                rs.getString("clientid"),
                rs.getString("kid"),
                rs.getString("alg"),
                rs.getString("publickey"),
                OAuthClientKeyStatus.valueOf(rs.getString("status")),
                toInstant(rs.getTimestamp("createddate")),
                toInstant(rs.getTimestamp("modifieddate")));
    }
}