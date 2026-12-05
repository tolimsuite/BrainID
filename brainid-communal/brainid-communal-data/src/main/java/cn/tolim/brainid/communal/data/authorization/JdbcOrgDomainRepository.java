package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Repository
public class JdbcOrgDomainRepository implements OrgDomainRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS =
            "id, instid, orgid, domain, verified, createdby, createddate";

    private static final String INSERT_DOMAIN = """
            insert into brainid_org_domains
                (id, instid, orgid, domain, verified, createdby, createddate)
            values (?, ?, ?, ?, 0, ?, current_timestamp)
            """;

    private static final String UPDATE_VERIFIED =
            "update brainid_org_domains set verified = ? where instid = ? and id = ?";

    private static final String DELETE_DOMAIN =
            "delete from brainid_org_domains where instid = ? and id = ?";

    private final JdbcTemplate jdbcTemplate;

    public JdbcOrgDomainRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<OrgDomain> list(String instId, String orgId, int limit, int offset) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select " + COLUMNS + " from brainid_org_domains"
                + where(instId, orgId, arguments)
                + " order by domain limit ? offset ?";
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql, mapper(), arguments.toArray());
    }

    @Override
    public long count(String instId, String orgId) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select count(1) from brainid_org_domains" + where(instId, orgId, arguments);
        Long count = jdbcTemplate.queryForObject(sql, Long.class, arguments.toArray());
        return count == null ? 0L : count;
    }

    @Override
    public OrgDomain findById(String instId, String id) {
        List<OrgDomain> domains = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_org_domains where instid = ? and id = ?",
                mapper(), instId, id);
        return domains.isEmpty() ? null : domains.getFirst();
    }

    @Override
    public OrgDomain findByDomain(String instId, String domain) {
        List<OrgDomain> domains = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_org_domains where instid = ? and domain = ?",
                mapper(), instId, domain);
        return domains.isEmpty() ? null : domains.getFirst();
    }

    @Override
    public List<OrgDomain> findByOrg(String instId, String orgId) {
        return jdbcTemplate.query(
                "select " + COLUMNS
                        + " from brainid_org_domains where instid = ? and orgid = ? order by domain",
                mapper(), instId, orgId);
    }

    @Override
    public OrgDomain insert(String instId, String orgId, String domain, String createdBy) {
        String id = ID_GENERATOR.generate();
        try {
            jdbcTemplate.update(INSERT_DOMAIN, id, instId, orgId, domain, createdBy);
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("ORG_DOMAIN_CONFLICT",
                    "The email domain is already mapped in this institution: " + domain,
                    exception);
        }
        return new OrgDomain(id, instId, orgId, domain, false, createdBy, Instant.now());
    }

    @Override
    public OrgDomain updateVerified(String instId, String id, boolean verified) {
        // PostgreSQL rejects a boolean parameter for the smallint column, so the flag is bound as 1/0.
        if (jdbcTemplate.update(UPDATE_VERIFIED, verified ? 1 : 0, instId, id) == 0) {
            throw new NotFoundException("ORG_DOMAIN_NOT_FOUND",
                    "Organization domain was not found: " + id);
        }
        return findById(instId, id);
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(DELETE_DOMAIN, instId, id) > 0;
    }

    private static String where(String instId, String orgId, List<Object> arguments) {
        StringBuilder sql = new StringBuilder(" where instid = ?");
        arguments.add(instId);
        if (orgId != null && !orgId.isBlank()) {
            sql.append(" and orgid = ?");
            arguments.add(orgId);
        }
        return sql.toString();
    }

    private static RowMapper<OrgDomain> mapper() {
        return (resultSet, rowNumber) -> new OrgDomain(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("orgid"),
                resultSet.getString("domain"),
                resultSet.getInt("verified") != 0,
                resultSet.getString("createdby"),
                createdDate(resultSet));
    }

    private static Instant createdDate(ResultSet resultSet) throws java.sql.SQLException {
        Timestamp timestamp = resultSet.getTimestamp("createddate");
        return timestamp == null ? null : timestamp.toInstant();
    }
}
