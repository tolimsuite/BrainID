package cn.tolim.brainid.communal.data.risk;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class IpRuleStore {

    private static final String COLUMNS =
            "id, instid, name, ruletype, cidr, status, description, createdby, createddate";
    private static final String GLOBAL_INST_ID = "*";

    private final JdbcTemplate jdbcTemplate;

    public IpRuleStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<IpRule> findEnabled(String instId) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_ip_rules"
                        + " where status = 1 and (instid = ? or instid = ?)"
                        + " order by createddate asc, id asc",
                IpRuleStore::mapRow,
                scopeOrGlobal(instId),
                GLOBAL_INST_ID);
    }

    public List<IpRule> page(String instId, int offset, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_ip_rules"
                        + " where instid = ? order by createddate desc, id desc"
                        + " limit ? offset ?",
                IpRuleStore::mapRow,
                instId,
                limit,
                offset);
    }

    public long count(String instId) {
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from brainid_ip_rules where instid = ?",
                Long.class,
                instId);
        return total;
    }

    public Optional<IpRule> find(String id, String instId) {
        List<IpRule> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_ip_rules where id = ? and instid = ?",
                IpRuleStore::mapRow,
                id,
                instId);
        return rows.stream().findFirst();
    }

    public void insert(IpRule rule) {
        jdbcTemplate.update("""
                insert into brainid_ip_rules
                    (id, instid, name, ruletype, cidr, status, description, createdby)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                rule.id(),
                rule.instId(),
                rule.name(),
                rule.ruleType().name(),
                rule.cidr(),
                rule.status(),
                rule.description(),
                rule.createdBy());
    }

    public boolean update(IpRule rule) {
        return jdbcTemplate.update("""
                update brainid_ip_rules
                   set name = ?, ruletype = ?, cidr = ?, status = ?, description = ?
                 where id = ? and instid = ?
                """,
                rule.name(),
                rule.ruleType().name(),
                rule.cidr(),
                rule.status(),
                rule.description(),
                rule.id(),
                rule.instId()) == 1;
    }

    public boolean delete(String id, String instId) {
        return jdbcTemplate.update(
                "delete from brainid_ip_rules where id = ? and instid = ?",
                id,
                instId) == 1;
    }

    private static String scopeOrGlobal(String instId) {
        return instId == null || instId.isBlank() ? GLOBAL_INST_ID : instId;
    }

    private static IpRule mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new IpRule(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                IpRuleType.valueOf(resultSet.getString("ruletype")),
                resultSet.getString("cidr"),
                resultSet.getInt("status"),
                resultSet.getString("description"),
                resultSet.getString("createdby"),
                createdDate == null ? null : createdDate.toInstant());
    }
}