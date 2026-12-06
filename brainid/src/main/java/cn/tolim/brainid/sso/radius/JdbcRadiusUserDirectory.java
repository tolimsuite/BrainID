package cn.tolim.brainid.sso.radius;

import org.apache.commons.lang3.StringUtils;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class JdbcRadiusUserDirectory implements RadiusUserDirectory {

    private static final String USERNAME_SQL = """
            select username, password, decipherable, status, islocked
            from brainid_userinfo
            where username = ?
            """;

    private static final String TENANT_USERNAME_SQL = """
            select username, password, decipherable, status, islocked
            from brainid_userinfo
            where username = ? and instid = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcRadiusUserDirectory(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<RadiusUserAccount> findByUsername(String username, String instId) {
        if (StringUtils.isBlank(instId)) {
            return jdbcTemplate.query(USERNAME_SQL,
                    JdbcRadiusUserDirectory::mapAccount, username);
        }
        return jdbcTemplate.query(TENANT_USERNAME_SQL,
                JdbcRadiusUserDirectory::mapAccount, username, instId);
    }

    private static RadiusUserAccount mapAccount(ResultSet resultSet, int rowNumber)
            throws SQLException {
        return new RadiusUserAccount(
                resultSet.getString("username"),
                resultSet.getString("password"),
                resultSet.getString("decipherable"),
                resultSet.getInt("status"),
                resultSet.getInt("islocked"));
    }
}