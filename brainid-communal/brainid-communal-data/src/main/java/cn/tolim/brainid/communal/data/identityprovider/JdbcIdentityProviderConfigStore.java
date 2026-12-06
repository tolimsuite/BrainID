package cn.tolim.brainid.communal.data.identityprovider;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcIdentityProviderConfigStore implements IdentityProviderConfigStore {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS = "id, instid, type, endpoint, api_key_ciphertext,"
            + " timeout_seconds, status, createdby, createddate, modifiedby, modifieddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcIdentityProviderConfigStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<IdentityProviderConfig> find(String instId, IdentityProviderType type) {
        List<IdentityProviderConfig> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_identity_provider_config"
                        + " where instid = ? and type = ?",
                JdbcIdentityProviderConfigStore::mapRow,
                instId,
                type.code());
        return rows.stream().findFirst();
    }

    @Override
    public List<IdentityProviderConfig> list(String instId, int limit, int offset) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_identity_provider_config"
                        + " where instid = ? order by type limit ? offset ?",
                JdbcIdentityProviderConfigStore::mapRow,
                instId,
                limit,
                offset);
    }

    @Override
    public long count(String instId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_identity_provider_config where instid = ?",
                Long.class,
                instId);
        return count == null ? 0L : count;
    }

    @Override
    public IdentityProviderConfig upsert(IdentityProviderConfig config) {
        String id = config.id() == null || config.id().isBlank()
                ? ID_GENERATOR.generate() : config.id();
        Instant createdDate = config.createdDate() == null ? Instant.now() : config.createdDate();
        jdbcTemplate.update("""
                insert into brainid_identity_provider_config
                    (id, instid, type, endpoint, api_key_ciphertext, timeout_seconds, status,
                     createdby, createddate, modifiedby, modifieddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                on conflict (instid, type) do update
                   set endpoint = excluded.endpoint,
                       api_key_ciphertext = excluded.api_key_ciphertext,
                       timeout_seconds = excluded.timeout_seconds,
                       status = excluded.status,
                       modifiedby = excluded.modifiedby,
                       modifieddate = excluded.modifieddate
                """,
                id,
                config.instId(),
                config.type().code(),
                config.endpoint(),
                config.apiKeyCiphertext(),
                config.timeoutSeconds(),
                config.status(),
                config.createdBy(),
                Timestamp.from(createdDate),
                config.modifiedBy(),
                config.modifiedDate() == null ? null : Timestamp.from(config.modifiedDate()));
        return find(config.instId(), config.type())
                .orElseThrow(() -> new IllegalStateException(
                        "Identity provider config was not persisted: " + config.instId()
                                + "/" + config.type().code()));
    }

    private static IdentityProviderConfig mapRow(ResultSet resultSet, int rowNumber)
            throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        Timestamp modifiedDate = resultSet.getTimestamp("modifieddate");
        return new IdentityProviderConfig(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                IdentityProviderType.fromCode(resultSet.getString("type")),
                resultSet.getString("endpoint"),
                resultSet.getString("api_key_ciphertext"),
                resultSet.getInt("timeout_seconds"),
                resultSet.getInt("status"),
                resultSet.getString("createdby"),
                createdDate == null ? null : createdDate.toInstant(),
                resultSet.getString("modifiedby"),
                modifiedDate == null ? null : modifiedDate.toInstant());
    }
}