package cn.tolim.brainid.communal.data.idm.recovery;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class JdbcRecoveryCodeRepository implements RecoveryCodeRepository {

    private static final String INSERT_SQL = """
            insert into brainid_recovery_codes (id, instid, userid, codehash, used, batch)
            values (?, ?, ?, ?, 0, ?)
            """;
    private static final String DELETE_UNUSED_SQL = """
            delete from brainid_recovery_codes where userid = ? and used = 0
            """;
    private static final String DELETE_ALL_SQL = """
            delete from brainid_recovery_codes where userid = ?
            """;
    private static final String SELECT_UNUSED_SQL = """
            select id, codehash from brainid_recovery_codes
            where userid = ? and used = 0
            order by createddate, id
            """;
    private static final String COUNT_UNUSED_SQL = """
            select count(*) from brainid_recovery_codes where userid = ? and used = 0
            """;
    private static final String MARK_USED_SQL = """
            update brainid_recovery_codes
            set used = 1, useddate = CURRENT_TIMESTAMP
            where id = ? and used = 0
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcRecoveryCodeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(String id, String instId, String userId, String codeHash, String batch) {
        jdbcTemplate.update(INSERT_SQL, id, instId, userId, codeHash, batch);
    }

    @Override
    public int deleteUnused(String userId) {
        return jdbcTemplate.update(DELETE_UNUSED_SQL, userId);
    }

    @Override
    public int deleteAll(String userId) {
        return jdbcTemplate.update(DELETE_ALL_SQL, userId);
    }

    @Override
    public List<RecoveryCodeEntry> findUnused(String userId) {
        return jdbcTemplate.query(SELECT_UNUSED_SQL,
                (resultSet, rowNumber) -> new RecoveryCodeEntry(
                        resultSet.getString("id"),
                        resultSet.getString("codehash")),
                userId);
    }

    @Override
    public int countUnused(String userId) {
        return jdbcTemplate.queryForObject(COUNT_UNUSED_SQL, Integer.class, userId);
    }

    @Override
    public boolean markUsed(String id) {
        return jdbcTemplate.update(MARK_USED_SQL, id) == 1;
    }
}