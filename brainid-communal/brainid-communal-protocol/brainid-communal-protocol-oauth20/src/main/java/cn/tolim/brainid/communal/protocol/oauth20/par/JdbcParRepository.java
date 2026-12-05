package cn.tolim.brainid.communal.protocol.oauth20.par;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class JdbcParRepository implements ParRepository {

    private static final String SELECT_COLUMNS = "select id, instid, clientid, requesturi, parameters::text as parameters, "
            + "expires, consumed, createddate from brainid_oauth_par";

    private static final TypeReference<Map<String, String>> PARAMETERS_TYPE = new TypeReference<>() {
    };

    private final JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public JdbcParRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(ParEntry entry) {
        jdbcTemplate.update("insert into brainid_oauth_par (id, instid, clientid, requesturi, parameters, "
                        + "expires, consumed, createddate) values (?, ?, ?, ?, cast(? as jsonb), ?, ?, ?)",
                entry.id(),
                entry.instId(),
                entry.clientId(),
                entry.requestUri(),
                write(entry.parameters()),
                Timestamp.from(entry.expiresAt()),
                entry.consumed(),
                Timestamp.from(entry.createdDate()));
    }

    @Override
    public Optional<ParEntry> findByRequestUri(String requestUri) {
        List<ParEntry> rows = jdbcTemplate.query(
                SELECT_COLUMNS + " where requesturi = ?", rowMapper(), requestUri);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    @Override
    public boolean markConsumed(String id) {
        return jdbcTemplate.update(
                "update brainid_oauth_par set consumed = true where id = ? and consumed = false", id) == 1;
    }

    private RowMapper<ParEntry> rowMapper() {
        return (rs, rowNum) -> mapRow(rs);
    }

    private ParEntry mapRow(ResultSet rs) throws SQLException {
        return new ParEntry(
                rs.getString("id"),
                rs.getString("instid"),
                rs.getString("clientid"),
                rs.getString("requesturi"),
                read(rs.getString("parameters")),
                toInstant(rs.getTimestamp("expires")),
                rs.getBoolean("consumed"),
                toInstant(rs.getTimestamp("createddate")));
    }

    private String write(Map<String, String> parameters) {
        try {
            return objectMapper.writeValueAsString(parameters);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize pushed authorization parameters", e);
        }
    }

    private Map<String, String> read(String parameters) {
        try {
            return objectMapper.readValue(parameters, PARAMETERS_TYPE);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to read pushed authorization parameters", e);
        }
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}