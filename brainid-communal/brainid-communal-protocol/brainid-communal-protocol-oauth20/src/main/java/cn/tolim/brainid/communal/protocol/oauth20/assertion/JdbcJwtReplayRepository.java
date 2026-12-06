package cn.tolim.brainid.communal.protocol.oauth20.assertion;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;

@Repository
public class JdbcJwtReplayRepository implements JwtReplayRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcJwtReplayRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean register(String jti, String clientId, String instId, Instant now, Instant expiresAt) {
        // An expired jti can never be replayed, so pruning keeps the table bounded by the assertion lifetime.
        jdbcTemplate.update("delete from brainid_oauth_jwt_replay where expiresat < ?",
                Timestamp.from(now));
        try {
            jdbcTemplate.update("insert into brainid_oauth_jwt_replay (jti, clientid, instid, expiresat) "
                            + "values (?, ?, ?, ?)",
                    jti, clientId, instId, Timestamp.from(expiresAt));
            return true;
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }
}