package cn.tolim.brainid.communal.data.keys;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcSigningKeyRepository implements SigningKeyRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS = "id, instid, name, purpose, algorithm, publickey,"
            + " privatekey_ciphertext, status, createdby, createddate, activateddate, retireddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcSigningKeyRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public long count(String instId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_signing_keys where instid = ?",
                Long.class,
                instId);
        return count == null ? 0L : count;
    }

    @Override
    public List<SigningKey> page(String instId, int offset, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_signing_keys where instid = ?"
                        + " order by createddate desc, id limit ? offset ?",
                JdbcSigningKeyRepository::mapRow,
                instId,
                limit,
                offset);
    }

    @Override
    public SigningKey find(String instId, String id) {
        List<SigningKey> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_signing_keys where instid = ? and id = ?",
                JdbcSigningKeyRepository::mapRow,
                instId,
                id);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    @Override
    public SigningKey findByName(String instId, SigningKeyPurpose purpose, String name) {
        List<SigningKey> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_signing_keys"
                        + " where instid = ? and purpose = ? and name = ?",
                JdbcSigningKeyRepository::mapRow,
                instId,
                purpose.value(),
                name);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    @Override
    public SigningKey findActive(String instId, SigningKeyPurpose purpose) {
        List<SigningKey> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_signing_keys"
                        + " where instid = ? and purpose = ? and status = ?",
                JdbcSigningKeyRepository::mapRow,
                instId,
                purpose.value(),
                SigningKeyStatus.ACTIVE.value());
        return rows.isEmpty() ? null : rows.getFirst();
    }

    @Override
    public List<SigningKey> findPublished(String instId, SigningKeyPurpose purpose) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_signing_keys"
                        + " where instid = ? and purpose = ? and status in (?, ?)"
                        + " order by createddate, id",
                JdbcSigningKeyRepository::mapRow,
                instId,
                purpose.value(),
                SigningKeyStatus.ACTIVE.value(),
                SigningKeyStatus.RETIRED.value());
    }

    @Override
    public SigningKey insert(SigningKey key) {
        String id = key.id() == null || key.id().isBlank() ? ID_GENERATOR.generate() : key.id();
        Instant createdDate = key.createdDate() == null ? Instant.now() : key.createdDate();
        try {
            jdbcTemplate.update("""
                    insert into brainid_signing_keys
                        (id, instid, name, purpose, algorithm, publickey, privatekey_ciphertext,
                         status, createdby, createddate, activateddate, retireddate)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id,
                    key.instId(),
                    key.name(),
                    key.purpose().value(),
                    key.algorithm().name(),
                    key.publicKey(),
                    key.privateKeyCiphertext(),
                    key.status().value(),
                    key.createdBy(),
                    Timestamp.from(createdDate),
                    timestamp(key.activatedDate()),
                    timestamp(key.retiredDate()));
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("SIGNING_KEY_CONFLICT",
                    "A signing key named " + key.name() + " or an active key for purpose "
                            + key.purpose().value() + " already exists", exception);
        }
        return find(key.instId(), id);
    }

    @Override
    public boolean activate(String instId, String id, Instant activatedDate) {
        try {
            return jdbcTemplate.update(
                    "update brainid_signing_keys set status = ?, activateddate = ?"
                            + " where instid = ? and id = ? and status = ?",
                    SigningKeyStatus.ACTIVE.value(),
                    timestamp(activatedDate),
                    instId,
                    id,
                    SigningKeyStatus.RETIRED.value()) > 0;
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("SIGNING_KEY_ACTIVE_CONFLICT",
                    "Another signing key is already active; key " + id + " was not activated",
                    exception);
        }
    }

    @Override
    public boolean retire(String instId, String id, Instant retiredDate) {
        return jdbcTemplate.update(
                "update brainid_signing_keys set status = ?, retireddate = ?"
                        + " where instid = ? and id = ? and status = ?",
                SigningKeyStatus.RETIRED.value(),
                timestamp(retiredDate),
                instId,
                id,
                SigningKeyStatus.ACTIVE.value()) > 0;
    }

    @Override
    public boolean retireActive(String instId, SigningKeyPurpose purpose, Instant retiredDate) {
        return jdbcTemplate.update(
                "update brainid_signing_keys set status = ?, retireddate = ?"
                        + " where instid = ? and purpose = ? and status = ?",
                SigningKeyStatus.RETIRED.value(),
                timestamp(retiredDate),
                instId,
                purpose.value(),
                SigningKeyStatus.ACTIVE.value()) > 0;
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(
                "delete from brainid_signing_keys where instid = ? and id = ?"
                        + " and status in (?, ?)",
                instId,
                id,
                SigningKeyStatus.RETIRED.value(),
                SigningKeyStatus.REVOKED.value()) > 0;
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static SigningKey mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new SigningKey(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                SigningKeyPurpose.fromValue(resultSet.getString("purpose")),
                SigningKeyAlgorithm.fromValue(resultSet.getString("algorithm")),
                resultSet.getString("publickey"),
                resultSet.getString("privatekey_ciphertext"),
                SigningKeyStatus.fromValue(resultSet.getString("status")),
                resultSet.getString("createdby"),
                instant(resultSet.getTimestamp("createddate")),
                instant(resultSet.getTimestamp("activateddate")),
                instant(resultSet.getTimestamp("retireddate")));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}