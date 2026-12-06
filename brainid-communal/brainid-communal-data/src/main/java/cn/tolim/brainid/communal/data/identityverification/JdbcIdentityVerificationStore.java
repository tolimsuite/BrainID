package cn.tolim.brainid.communal.data.identityverification;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcIdentityVerificationStore implements IdentityVerificationStore {

    private static final String COLUMNS = "id, instid, userid, type, provider, status, score,"
            + " reference, detail, createdby, createddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcIdentityVerificationStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(IdentityVerification verification) {
        jdbcTemplate.update("""
                insert into brainid_identity_verifications
                    (id, instid, userid, type, provider, status, score,
                     reference, detail, createdby, createddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                verification.id(),
                verification.instId(),
                verification.userId(),
                verification.type().code(),
                verification.provider(),
                verification.status().code(),
                verification.score(),
                verification.reference(),
                verification.detail(),
                verification.createdBy(),
                Timestamp.from(verification.createdDate()));
    }

    @Override
    public Optional<IdentityVerification> findById(String id, String instId, String userId) {
        List<IdentityVerification> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_identity_verifications"
                        + " where id = ? and instid = ? and userid = ?",
                JdbcIdentityVerificationStore::mapRow,
                id,
                instId,
                userId);
        return rows.stream().findFirst();
    }

    @Override
    public Optional<IdentityVerification> findByReference(String reference, String instId,
                                                          String userId) {
        List<IdentityVerification> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_identity_verifications"
                        + " where reference = ? and instid = ? and userid = ?",
                JdbcIdentityVerificationStore::mapRow,
                reference,
                instId,
                userId);
        return rows.stream().findFirst();
    }

    @Override
    public Optional<IdentityVerification> findLatest(String instId, String userId,
                                                     IdentityVerificationType type) {
        List<IdentityVerification> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_identity_verifications"
                        + " where instid = ? and userid = ? and type = ?"
                        + " order by createddate desc, id desc limit 1",
                JdbcIdentityVerificationStore::mapRow,
                instId,
                userId,
                type.code());
        return rows.stream().findFirst();
    }

    @Override
    public boolean updateStatus(IdentityVerification verification) {
        return jdbcTemplate.update("""
                update brainid_identity_verifications
                   set status = ?, score = ?, detail = ?
                 where id = ? and instid = ? and userid = ?
                """,
                verification.status().code(),
                verification.score(),
                verification.detail(),
                verification.id(),
                verification.instId(),
                verification.userId()) == 1;
    }

    private static IdentityVerification mapRow(ResultSet resultSet, int rowNumber)
            throws SQLException {
        BigDecimal score = resultSet.getBigDecimal("score");
        return new IdentityVerification(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("userid"),
                IdentityVerificationType.fromCode(resultSet.getString("type")),
                resultSet.getString("provider"),
                IdentityVerificationStatus.fromCode(resultSet.getString("status")),
                score == null ? null : score.doubleValue(),
                resultSet.getString("reference"),
                resultSet.getString("detail"),
                resultSet.getString("createdby"),
                resultSet.getTimestamp("createddate").toInstant());
    }
}