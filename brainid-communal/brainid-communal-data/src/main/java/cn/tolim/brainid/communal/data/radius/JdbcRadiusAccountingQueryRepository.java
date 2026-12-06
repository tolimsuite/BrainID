package cn.tolim.brainid.communal.data.radius;

import org.apache.commons.lang3.StringUtils;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public final class JdbcRadiusAccountingQueryRepository implements RadiusAccountingQueryRepository {

    private static final String COLUMNS = "id, instid, sessionid, username, nasip, nasport,"
            + " status, inputoctets, outputoctets, sessiontime, eventtime, createddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcRadiusAccountingQueryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<RadiusAccountingRecord> page(String instId, RadiusAccountingFilter filter,
                                             int limit, int offset) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select " + COLUMNS + " from brainid_radius_accounting"
                + conditions(instId, filter, arguments)
                + " order by eventtime desc, id limit ? offset ?";
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql, JdbcRadiusAccountingQueryRepository::mapRow,
                arguments.toArray());
    }

    @Override
    public long count(String instId, RadiusAccountingFilter filter) {
        List<Object> arguments = new ArrayList<>();
        String sql = "select count(*) from brainid_radius_accounting"
                + conditions(instId, filter, arguments);
        Long total = jdbcTemplate.queryForObject(sql, Long.class, arguments.toArray());
        return total == null ? 0L : total;
    }

    private static String conditions(String instId, RadiusAccountingFilter filter,
                                     List<Object> arguments) {
        StringBuilder conditions = new StringBuilder(" where instid = ?");
        arguments.add(instId);
        if (StringUtils.isNotBlank(filter.sessionId())) {
            conditions.append(" and sessionid = ?");
            arguments.add(filter.sessionId());
        }
        if (StringUtils.isNotBlank(filter.username())) {
            conditions.append(" and username = ?");
            arguments.add(filter.username());
        }
        if (StringUtils.isNotBlank(filter.nasIp())) {
            conditions.append(" and nasip = ?");
            arguments.add(filter.nasIp());
        }
        if (StringUtils.isNotBlank(filter.status())) {
            conditions.append(" and status = ?");
            arguments.add(filter.status());
        }
        if (filter.from() != null) {
            conditions.append(" and eventtime >= ?");
            arguments.add(Timestamp.from(filter.from()));
        }
        if (filter.to() != null) {
            conditions.append(" and eventtime <= ?");
            arguments.add(Timestamp.from(filter.to()));
        }
        return conditions.toString();
    }

    private static RadiusAccountingRecord mapRow(ResultSet resultSet, int rowNumber)
            throws SQLException {
        return new RadiusAccountingRecord(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("sessionid"),
                resultSet.getString("username"),
                resultSet.getString("nasip"),
                resultSet.getInt("nasport"),
                resultSet.getString("status"),
                resultSet.getLong("inputoctets"),
                resultSet.getLong("outputoctets"),
                resultSet.getLong("sessiontime"),
                resultSet.getTimestamp("eventtime").toInstant(),
                resultSet.getTimestamp("createddate").toInstant());
    }
}