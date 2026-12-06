package cn.tolim.brainid.communal.data.governance;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcSodRuleRepository implements SodRuleRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS =
            "id, instid, name, rolea, roleb, severity, status, createdby, createddate";

    private static final String INSERT_RULE = """
            insert into brainid_sod_rules
                (id, instid, name, rolea, roleb, severity, status, createdby, createddate)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String UPDATE_RULE = """
            update brainid_sod_rules
               set name = ?, rolea = ?, roleb = ?, severity = ?, status = ?
             where instid = ? and id = ?
            """;

    private static final String DELETE_RULE =
            "delete from brainid_sod_rules where instid = ? and id = ?";

    private final JdbcTemplate jdbcTemplate;

    public JdbcSodRuleRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<SodRule> page(String instId, int offset, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_sod_rules where instid = ?"
                        + " order by name, id limit ? offset ?",
                mapper(), instId, limit, offset);
    }

    @Override
    public List<SodRule> enabled(String instId) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_sod_rules"
                        + " where instid = ? and status = " + SodRule.ENABLED
                        + " order by name, id",
                mapper(), instId);
    }

    @Override
    public long count(String instId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_sod_rules where instid = ?", Long.class, instId);
        return count == null ? 0L : count;
    }

    @Override
    public SodRule find(String instId, String id) {
        List<SodRule> rules = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_sod_rules where instid = ? and id = ?",
                mapper(), instId, id);
        return rules.isEmpty() ? null : rules.getFirst();
    }

    @Override
    public SodRule insert(SodRule rule) {
        String id = rule.id() == null || rule.id().isBlank()
                ? ID_GENERATOR.generate() : rule.id();
        Instant createdDate = rule.createdDate() == null ? Instant.now() : rule.createdDate();
        jdbcTemplate.update(INSERT_RULE,
                id,
                rule.instId(),
                rule.name(),
                rule.roleA(),
                rule.roleB(),
                rule.severity().name(),
                rule.status(),
                rule.createdBy(),
                Timestamp.from(createdDate));
        return find(rule.instId(), id);
    }

    @Override
    public SodRule update(SodRule rule) {
        jdbcTemplate.update(UPDATE_RULE,
                rule.name(),
                rule.roleA(),
                rule.roleB(),
                rule.severity().name(),
                rule.status(),
                rule.instId(),
                rule.id());
        return find(rule.instId(), rule.id());
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(DELETE_RULE, instId, id) > 0;
    }

    private static RowMapper<SodRule> mapper() {
        return JdbcSodRuleRepository::mapRow;
    }

    private static SodRule mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new SodRule(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                resultSet.getString("rolea"),
                resultSet.getString("roleb"),
                SodSeverity.valueOf(resultSet.getString("severity")),
                resultSet.getInt("status"),
                resultSet.getString("createdby"),
                createdDate == null ? null : createdDate.toInstant());
    }
}