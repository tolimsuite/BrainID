package cn.tolim.brainid.communal.data.notification;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

@Repository
public class NotificationLogStore {

    private static final String COLUMNS =
            "id, instid, channel, recipient, templatecode, status, error, createddate";

    private final JdbcTemplate jdbcTemplate;

    public NotificationLogStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(NotificationLog log) {
        jdbcTemplate.update("""
                insert into brainid_notification_log
                    (id, instid, channel, recipient, templatecode, status, error, createddate)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                log.id(),
                log.instId(),
                log.channel().name(),
                log.recipient(),
                log.templateCode(),
                log.status(),
                log.error(),
                Timestamp.from(log.createdDate()));
    }

    public List<NotificationLog> page(String instId, int offset, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_notification_log"
                        + " where instid = ? order by createddate desc, id desc"
                        + " limit ? offset ?",
                NotificationLogStore::mapRow,
                instId,
                limit,
                offset);
    }

    public long count(String instId) {
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from brainid_notification_log where instid = ?",
                Long.class,
                instId);
        return total;
    }

    private static NotificationLog mapRow(ResultSet resultSet, int rowNumber)
            throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new NotificationLog(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                NotificationChannel.valueOf(resultSet.getString("channel")),
                resultSet.getString("recipient"),
                resultSet.getString("templatecode"),
                resultSet.getString("status"),
                resultSet.getString("error"),
                createdDate == null ? null : createdDate.toInstant());
    }
}