package cn.tolim.brainid.communal.data.radius;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.apache.commons.lang3.StringUtils;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class JdbcRadiusClientRepository implements RadiusClientRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS = "id, instid, name, cidr, secret_ciphertext, status,"
            + " createddate";

    private static final String ACTIVE_SQL = "select " + COLUMNS
            + " from brainid_radius_clients where status = 1";

    private static final String TENANT_ACTIVE_SQL = ACTIVE_SQL + " and instid = ?";

    private final JdbcTemplate jdbcTemplate;

    public JdbcRadiusClientRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<RadiusClient> findActive(String instId) {
        if (StringUtils.isBlank(instId)) {
            return jdbcTemplate.query(ACTIVE_SQL, JdbcRadiusClientRepository::mapRow);
        }
        return jdbcTemplate.query(TENANT_ACTIVE_SQL, JdbcRadiusClientRepository::mapRow, instId);
    }

    @Override
    public List<RadiusClient> page(String instId, int limit, int offset) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_radius_clients where instid = ?"
                        + " order by createddate desc, id limit ? offset ?",
                JdbcRadiusClientRepository::mapRow,
                instId,
                limit,
                offset);
    }

    @Override
    public long count(String instId) {
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from brainid_radius_clients where instid = ?",
                Long.class,
                instId);
        return total == null ? 0L : total;
    }

    @Override
    public Optional<RadiusClient> find(String instId, String id) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_radius_clients where instid = ? and id = ?",
                JdbcRadiusClientRepository::mapRow,
                instId,
                id).stream().findFirst();
    }

    @Override
    public RadiusClient insert(RadiusClient client) {
        String id = client.id() == null || client.id().isBlank()
                ? ID_GENERATOR.generate() : client.id();
        Instant createdDate = client.createdDate() == null ? Instant.now() : client.createdDate();
        jdbcTemplate.update("""
                insert into brainid_radius_clients
                    (id, instid, name, cidr, secret_ciphertext, status, createddate)
                values (?, ?, ?, ?, ?, ?, ?)
                """,
                id,
                client.instId(),
                client.name(),
                client.cidr(),
                client.secretCiphertext(),
                client.status(),
                Timestamp.from(createdDate));
        return new RadiusClient(id, client.instId(), client.name(), client.cidr(),
                client.secretCiphertext(), client.status(), createdDate);
    }

    @Override
    public boolean update(RadiusClient client) {
        return jdbcTemplate.update("""
                update brainid_radius_clients
                   set name = ?, cidr = ?, secret_ciphertext = ?, status = ?
                 where instid = ? and id = ?
                """,
                client.name(),
                client.cidr(),
                client.secretCiphertext(),
                client.status(),
                client.instId(),
                client.id()) == 1;
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(
                "delete from brainid_radius_clients where instid = ? and id = ?",
                instId,
                id) == 1;
    }

    private static RadiusClient mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new RadiusClient(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                resultSet.getString("cidr"),
                resultSet.getBytes("secret_ciphertext"),
                resultSet.getInt("status"),
                createdDate == null ? null : createdDate.toInstant());
    }
}