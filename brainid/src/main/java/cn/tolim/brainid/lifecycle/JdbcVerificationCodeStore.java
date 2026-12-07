package cn.tolim.brainid.lifecycle;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcVerificationCodeStore implements VerificationCodeStore {

    private static final String COLUMNS =
            "id, instid, userid, type, destination, codehash, purpose, expires, consumed, "
                    + "attempts, createddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcVerificationCodeStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(VerificationCode code) {
        jdbcTemplate.update("""
                insert into brainid_verification
                    (id, instid, userid, type, destination, codehash, purpose, expires,
                     consumed, attempts, createddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                code.id(),
                code.instId(),
                code.userId(),
                code.type().name(),
                code.destination(),
                code.codeHash(),
                code.purpose(),
                Timestamp.from(code.expires()),
                code.consumed() ? 1 : 0,
                code.attempts(),
                Timestamp.from(code.createdDate()));
    }

    @Override
    public Optional<VerificationCode> findLatestPending(String userId, VerificationChannel type,
                                                        String purpose) {
        List<VerificationCode> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_verification"
                        + " where userid = ? and type = ? and purpose = ? and consumed = 0"
                        + " order by createddate desc, id desc limit 1",
                JdbcVerificationCodeStore::mapRow,
                userId,
                type.name(),
                purpose);
        return rows.stream().findFirst();
    }

    @Override
    public Optional<VerificationCode> findLatestPending(String userId, VerificationChannel type,
                                                        String destination, String purpose) {
        List<VerificationCode> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_verification"
                        + " where userid = ? and type = ? and destination = ? and purpose = ?"
                        + " and consumed = 0"
                        + " order by createddate desc, id desc limit 1",
                JdbcVerificationCodeStore::mapRow,
                userId,
                type.name(),
                destination,
                purpose);
        return rows.stream().findFirst();
    }

    @Override
    public void incrementAttempts(String id) {
        jdbcTemplate.update(
                "update brainid_verification set attempts = attempts + 1 where id = ?", id);
    }

    @Override
    public boolean consume(String id) {
        return jdbcTemplate.update("""
                update brainid_verification
                   set consumed = 1
                 where id = ?
                   and consumed = 0
                """, id) == 1;
    }

    private static VerificationCode mapRow(ResultSet resultSet, int rowNumber)
            throws SQLException {
        return new VerificationCode(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("userid"),
                VerificationChannel.valueOf(resultSet.getString("type")),
                resultSet.getString("destination"),
                resultSet.getString("codehash"),
                resultSet.getString("purpose"),
                resultSet.getTimestamp("expires").toInstant(),
                resultSet.getInt("consumed") == 1,
                resultSet.getInt("attempts"),
                resultSet.getTimestamp("createddate").toInstant());
    }
}