package cn.tolim.brainid.communal.data.siem;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcSiemTargetRepository implements SiemTargetRepository {

    private static final String COLUMNS =
            "id, instid, name, host, port, protocol, format, facility, tls, status, createdby,"
                    + " createddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcSiemTargetRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(SiemTarget target) {
        jdbcTemplate.update("""
                insert into brainid_siem_targets
                    (id, instid, name, host, port, protocol, format, facility, tls, status,
                     createdby, createddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                target.id(),
                target.instId(),
                target.name(),
                target.host(),
                target.port(),
                target.protocol().name(),
                target.format().name(),
                target.facility(),
                target.tls() ? 1 : 0,
                target.status(),
                target.createdBy(),
                Timestamp.from(target.createdDate()));
    }

    @Override
    public Optional<SiemTarget> find(String instId, String id) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_siem_targets where instid = ? and id = ?",
                JdbcSiemTargetRepository::mapRow,
                instId,
                id).stream().findFirst();
    }

    @Override
    public boolean update(SiemTarget target) {
        return jdbcTemplate.update("""
                update brainid_siem_targets
                   set name = ?, host = ?, port = ?, protocol = ?, format = ?, facility = ?,
                       tls = ?, status = ?
                 where instid = ? and id = ?
                """,
                target.name(),
                target.host(),
                target.port(),
                target.protocol().name(),
                target.format().name(),
                target.facility(),
                target.tls() ? 1 : 0,
                target.status(),
                target.instId(),
                target.id()) == 1;
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(
                "delete from brainid_siem_targets where instid = ? and id = ?",
                instId,
                id) == 1;
    }

    @Override
    public List<SiemTarget> page(String instId, int limit, int offset) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_siem_targets"
                        + " where instid = ? order by createddate desc, id limit ? offset ?",
                JdbcSiemTargetRepository::mapRow,
                instId,
                limit,
                offset);
    }

    @Override
    public long count(String instId) {
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from brainid_siem_targets where instid = ?",
                Long.class,
                instId);
        return total == null ? 0L : total;
    }

    @Override
    public List<SiemTarget> active() {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_siem_targets"
                        + " where status = ? order by createddate asc, id asc",
                JdbcSiemTargetRepository::mapRow,
                SiemTarget.ACTIVE);
    }

    private static SiemTarget mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new SiemTarget(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                resultSet.getString("host"),
                resultSet.getInt("port"),
                SiemProtocol.valueOf(resultSet.getString("protocol")),
                SiemFormat.valueOf(resultSet.getString("format")),
                resultSet.getInt("facility"),
                resultSet.getInt("tls") == 1,
                resultSet.getInt("status"),
                resultSet.getString("createdby"),
                createdDate == null ? null : createdDate.toInstant());
    }
}