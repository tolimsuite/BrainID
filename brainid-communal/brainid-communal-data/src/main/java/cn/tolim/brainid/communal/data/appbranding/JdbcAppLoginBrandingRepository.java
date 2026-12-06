package cn.tolim.brainid.communal.data.appbranding;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcAppLoginBrandingRepository implements AppLoginBrandingRepository {

    private static final String SELECT_COLUMNS = "select appid, instid, displayname, logourl, "
            + "backgroundcolor, primarycolor, footertext, customcss, updatedby, updateddate "
            + "from brainid_app_login_branding";

    private static final RowMapper<AppLoginBranding> ROW_MAPPER =
            JdbcAppLoginBrandingRepository::mapRow;

    private final JdbcTemplate jdbcTemplate;

    public JdbcAppLoginBrandingRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<AppLoginBranding> find(String instId, String appId) {
        return first(SELECT_COLUMNS + " where instid = ? and appid = ?", instId, appId);
    }

    @Override
    public Optional<AppLoginBranding> findByAppId(String appId) {
        return first(SELECT_COLUMNS + " where appid = ?", appId);
    }

    @Override
    public void upsert(AppLoginBranding branding) {
        jdbcTemplate.update("""
                insert into brainid_app_login_branding
                    (appid, instid, displayname, logourl, backgroundcolor, primarycolor,
                     footertext, customcss, updatedby, updateddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                on conflict (appid, instid) do update
                   set displayname = excluded.displayname,
                       logourl = excluded.logourl,
                       backgroundcolor = excluded.backgroundcolor,
                       primarycolor = excluded.primarycolor,
                       footertext = excluded.footertext,
                       customcss = excluded.customcss,
                       updatedby = excluded.updatedby,
                       updateddate = excluded.updateddate
                """,
                branding.appId(),
                branding.instId(),
                branding.displayName(),
                branding.logoUrl(),
                branding.backgroundColor(),
                branding.primaryColor(),
                branding.footerText(),
                branding.customCss(),
                branding.updatedBy(),
                Timestamp.from(branding.updatedDate()));
    }

    private Optional<AppLoginBranding> first(String sql, Object... args) {
        List<AppLoginBranding> rows = jdbcTemplate.query(sql, ROW_MAPPER, args);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    private static AppLoginBranding mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new AppLoginBranding(
                resultSet.getString("appid"),
                resultSet.getString("instid"),
                resultSet.getString("displayname"),
                resultSet.getString("logourl"),
                resultSet.getString("backgroundcolor"),
                resultSet.getString("primarycolor"),
                resultSet.getString("footertext"),
                resultSet.getString("customcss"),
                resultSet.getString("updatedby"),
                resultSet.getTimestamp("updateddate").toInstant());
    }
}