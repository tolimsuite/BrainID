package cn.tolim.brainid.communal.data.machine;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcPersonalAccessTokenRepository implements PersonalAccessTokenRepository {

    private static final String SELECT_COLUMNS = "select id, instid, userid, name, tokenprefix, tokenhash, "
            + "scopes, expiresat, lastused, status, createddate from brainid_personal_access_tokens";

    private static final RowMapper<PersonalAccessToken> ROW_MAPPER =
            JdbcPersonalAccessTokenRepository::mapRow;

    private final JdbcTemplate jdbcTemplate;

    public JdbcPersonalAccessTokenRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(PersonalAccessToken token) {
        jdbcTemplate.update("insert into brainid_personal_access_tokens (id, instid, userid, name, "
                        + "tokenprefix, tokenhash, scopes, expiresat, lastused, status, createddate) "
                        + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                token.id(),
                token.instId(),
                token.userId(),
                token.name(),
                token.tokenPrefix(),
                token.tokenHash(),
                token.scopes(),
                Timestamp.from(token.expiresAt()),
                toTimestamp(token.lastUsed()),
                token.status().name(),
                Timestamp.from(token.createdDate()));
    }

    @Override
    public Optional<PersonalAccessToken> findByPrefix(String tokenPrefix) {
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(
                    SELECT_COLUMNS + " where tokenprefix = ?", ROW_MAPPER, tokenPrefix));
        } catch (EmptyResultDataAccessException exception) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<PersonalAccessToken> find(String instId, String userId, String id) {
        List<PersonalAccessToken> rows = jdbcTemplate.query(
                SELECT_COLUMNS + " where instid = ? and userid = ? and id = ?",
                ROW_MAPPER, instId, userId, id);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    @Override
    public List<PersonalAccessToken> pageByUser(String instId, String userId, int offset, int limit) {
        return pageByUser(instId, userId, null, null, offset, limit);
    }

    @Override
    public long countByUser(String instId, String userId) {
        return countByUser(instId, userId, null, null);
    }

    @Override
    public List<PersonalAccessToken> pageByUser(String instId, String userId, String query,
                                                PersonalAccessTokenStatus status,
                                                int offset, int limit) {
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        arguments.add(userId);
        String sql = SELECT_COLUMNS + " where instid = ? and userid = ?"
                + filters(query, status, arguments)
                + " order by createddate desc limit ? offset ?";
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql, ROW_MAPPER, arguments.toArray());
    }

    @Override
    public long countByUser(String instId, String userId, String query,
                            PersonalAccessTokenStatus status) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select count(*) from brainid_personal_access_tokens"
                + " where instid = ? and userid = ?" + filters(query, status, arguments);
        arguments.add(0, instId);
        arguments.add(1, userId);
        Long count = jdbcTemplate.queryForObject(sql, Long.class, arguments.toArray());
        return count == null ? 0 : count;
    }

    @Override
    public boolean revoke(String instId, String userId, String id) {
        return jdbcTemplate.update("update brainid_personal_access_tokens set status = ? "
                        + "where instid = ? and userid = ? and id = ?",
                PersonalAccessTokenStatus.REVOKED.name(), instId, userId, id) == 1;
    }

    @Override
    public void updateLastUsed(String id, Instant lastUsed) {
        jdbcTemplate.update("update brainid_personal_access_tokens set lastused = ? where id = ?",
                Timestamp.from(lastUsed), id);
    }

    private static String filters(String query, PersonalAccessTokenStatus status,
                                  List<Object> arguments) {
        StringBuilder sql = new StringBuilder();
        if (query != null) {
            String pattern = "%" + query + "%";
            sql.append(" and (name ilike ? or tokenprefix ilike ?)");
            arguments.add(pattern);
            arguments.add(pattern);
        }
        if (status != null) {
            sql.append(" and status = ?");
            arguments.add(status.name());
        }
        return sql.toString();
    }

    private static Timestamp toTimestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static PersonalAccessToken mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new PersonalAccessToken(
                rs.getString("id"),
                rs.getString("instid"),
                rs.getString("userid"),
                rs.getString("name"),
                rs.getString("tokenprefix"),
                rs.getString("tokenhash"),
                rs.getString("scopes"),
                toInstant(rs.getTimestamp("expiresat")),
                toInstant(rs.getTimestamp("lastused")),
                PersonalAccessTokenStatus.valueOf(rs.getString("status")),
                toInstant(rs.getTimestamp("createddate")));
    }
}