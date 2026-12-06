package cn.tolim.brainid.sso.passwordless;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcMagicLinkStore implements MagicLinkStore {

    private static final String COLUMNS =
            "id, instid, userid, email, tokenhash, expiresat, used, createddate, useddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcMagicLinkStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(MagicLink link) {
        jdbcTemplate.update("""
                insert into brainid_magic_links
                    (id, instid, userid, email, tokenhash, expiresat, used, createddate, useddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                link.id(),
                link.instId(),
                link.userId(),
                link.email(),
                link.tokenHash(),
                Timestamp.from(link.expiresAt()),
                link.used() ? 1 : 0,
                Timestamp.from(link.createdDate()),
                link.usedDate() == null ? null : Timestamp.from(link.usedDate()));
    }

    @Override
    public Optional<MagicLink> findByTokenHash(String tokenHash) {
        List<MagicLink> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_magic_links where tokenhash = ?",
                JdbcMagicLinkStore::mapRow,
                tokenHash);
        return rows.stream().findFirst();
    }

    @Override
    public boolean markUsed(String id, Instant usedAt) {
        Timestamp used = Timestamp.from(usedAt);
        return jdbcTemplate.update("""
                update brainid_magic_links
                   set used = 1, useddate = ?
                 where id = ?
                   and used = 0
                   and expiresat > ?
                """, used, id, used) == 1;
    }

    private static MagicLink mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp usedDate = resultSet.getTimestamp("useddate");
        return new MagicLink(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("userid"),
                resultSet.getString("email"),
                resultSet.getString("tokenhash"),
                resultSet.getTimestamp("expiresat").toInstant(),
                resultSet.getInt("used") == 1,
                resultSet.getTimestamp("createddate").toInstant(),
                usedDate == null ? null : usedDate.toInstant());
    }
}