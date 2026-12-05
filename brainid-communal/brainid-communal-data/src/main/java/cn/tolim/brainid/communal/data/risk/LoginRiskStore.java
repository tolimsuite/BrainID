package cn.tolim.brainid.communal.data.risk;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class LoginRiskStore {

    private static final String COLUMNS =
            "id, instid, userid, username, ip, score, level, factors, createddate";
    private static final String SUCCESS_RESULT = "success";

    private final JdbcTemplate jdbcTemplate;

    public LoginRiskStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(LoginRisk risk) {
        jdbcTemplate.update("""
                insert into brainid_login_risk
                    (id, instid, userid, username, ip, score, level, factors, createddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                risk.id(),
                risk.instId(),
                risk.userId(),
                risk.username(),
                risk.ip(),
                risk.score(),
                risk.level().name(),
                risk.factors(),
                Timestamp.from(risk.createdDate()));
    }

    public int countFailedLogins(String userId, Instant since) {
        Integer total = jdbcTemplate.queryForObject("""
                select count(*) from brainid_history_login
                 where userid = ? and message <> ? and logintime >= ?
                """,
                Integer.class,
                userId,
                SUCCESS_RESULT,
                Timestamp.from(since));
        return total == null ? 0 : total;
    }

    public boolean ipSeen(String userId, String ip, Instant since) {
        Boolean seen = jdbcTemplate.queryForObject("""
                select exists (
                    select 1 from brainid_history_login
                     where userid = ? and sourceip = ? and logintime >= ?
                )
                """,
                Boolean.class,
                userId,
                ip,
                Timestamp.from(since));
        return Boolean.TRUE.equals(seen);
    }

    public boolean userAgentSeen(String userId, String agentMarker, Instant since) {
        Boolean seen = jdbcTemplate.queryForObject("""
                select exists (
                    select 1 from brainid_login_risk
                     where userid = ? and factors like ? and createddate >= ?
                )
                """,
                Boolean.class,
                userId,
                "%" + agentMarker + "%",
                Timestamp.from(since));
        return Boolean.TRUE.equals(seen);
    }

    public Optional<IpRegionResolver.RegionSnapshot> lastSuccessfulRegion(String userId) {
        List<IpRegionResolver.RegionSnapshot> rows = jdbcTemplate.query("""
                select country, province from brainid_history_login
                 where userid = ? and message = ?
                 order by logintime desc limit 1
                """,
                (resultSet, rowNumber) -> new IpRegionResolver.RegionSnapshot(
                        resultSet.getString("country"),
                        resultSet.getString("province"),
                        null),
                userId,
                SUCCESS_RESULT);
        return rows.stream().findFirst();
    }

    public List<LoginRisk> page(String instId, String userId, String level,
                                Instant from, Instant to, int offset, int limit) {
        StringBuilder sql = new StringBuilder(
                "select " + COLUMNS + " from brainid_login_risk where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        appendFilters(sql, arguments, userId, level, from, to);
        sql.append(" order by createddate desc, id desc limit ? offset ?");
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql.toString(), LoginRiskStore::mapRow, arguments.toArray());
    }

    public long count(String instId, String userId, String level, Instant from, Instant to) {
        StringBuilder sql = new StringBuilder(
                "select count(*) from brainid_login_risk where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        appendFilters(sql, arguments, userId, level, from, to);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, arguments.toArray());
        return total;
    }

    public List<LevelCount> levelCounts(String instId, Instant since) {
        return jdbcTemplate.query("""
                select level, count(*) as total from brainid_login_risk
                 where instid = ? and createddate >= ?
                 group by level
                """,
                (resultSet, rowNumber) -> new LevelCount(
                        resultSet.getString("level"),
                        resultSet.getLong("total")),
                instId,
                Timestamp.from(since));
    }

    public List<String> factorsSince(String instId, Instant since) {
        return jdbcTemplate.queryForList("""
                select factors from brainid_login_risk
                 where instid = ? and createddate >= ? and factors is not null
                """,
                String.class,
                instId,
                Timestamp.from(since));
    }

    private static void appendFilters(StringBuilder sql, List<Object> arguments,
                                      String userId, String level, Instant from, Instant to) {
        if (userId != null) {
            sql.append(" and userid = ?");
            arguments.add(userId);
        }
        if (level != null) {
            sql.append(" and level = ?");
            arguments.add(level);
        }
        if (from != null) {
            sql.append(" and createddate >= ?");
            arguments.add(Timestamp.from(from));
        }
        if (to != null) {
            sql.append(" and createddate < ?");
            arguments.add(Timestamp.from(to));
        }
    }

    private static LoginRisk mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new LoginRisk(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("userid"),
                resultSet.getString("username"),
                resultSet.getString("ip"),
                resultSet.getInt("score"),
                RiskLevel.of(resultSet.getString("level")),
                resultSet.getString("factors"),
                createdDate == null ? null : createdDate.toInstant());
    }

    public record LevelCount(String level, long count) {
    }
}