package cn.tolim.brainid.communal.data.notification;

import cn.tolim.brainid.communal.core.error.ConflictException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class NotificationTemplateStore {

    private static final String COLUMNS =
            "id, instid, code, channel, locale, subject, body, status, createdby, createddate";

    private final JdbcTemplate jdbcTemplate;

    public NotificationTemplateStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<NotificationTemplate> page(String instId, String code, int offset, int limit) {
        StringBuilder sql = new StringBuilder(
                "select " + COLUMNS + " from brainid_notification_template where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        if (code != null) {
            sql.append(" and code = ?");
            arguments.add(code);
        }
        sql.append(" order by createddate desc, id desc limit ? offset ?");
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql.toString(),
                NotificationTemplateStore::mapRow, arguments.toArray());
    }

    public long count(String instId, String code) {
        StringBuilder sql = new StringBuilder(
                "select count(*) from brainid_notification_template where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        if (code != null) {
            sql.append(" and code = ?");
            arguments.add(code);
        }
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class, arguments.toArray());
        return total;
    }

    public Optional<NotificationTemplate> find(String id, String instId) {
        List<NotificationTemplate> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_notification_template"
                        + " where id = ? and instid = ?",
                NotificationTemplateStore::mapRow,
                id,
                instId);
        return rows.stream().findFirst();
    }

    public boolean exists(String instId, String code, NotificationChannel channel,
                          String locale, String excludeId) {
        Long total = jdbcTemplate.queryForObject("""
                select count(*) from brainid_notification_template
                 where instid = ? and code = ? and channel = ? and locale = ? and id <> ?
                """,
                Long.class,
                instId,
                code,
                channel.name(),
                locale,
                excludeId == null ? "" : excludeId);
        return total != null && total > 0;
    }

    public void insert(NotificationTemplate template) {
        try {
            jdbcTemplate.update("""
                    insert into brainid_notification_template
                        (id, instid, code, channel, locale, subject, body, status, createdby)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    template.id(),
                    template.instId(),
                    template.code(),
                    template.channel().name(),
                    template.locale(),
                    template.subject(),
                    template.body(),
                    template.status(),
                    template.createdBy());
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("NOTIFICATION_TEMPLATE_DUPLICATE",
                    "A notification template already exists for code " + template.code()
                            + ", channel " + template.channel() + " and locale "
                            + template.locale(), exception);
        }
    }

    public boolean update(NotificationTemplate template) {
        try {
            return jdbcTemplate.update("""
                    update brainid_notification_template
                       set code = ?, channel = ?, locale = ?, subject = ?, body = ?, status = ?
                     where id = ? and instid = ?
                    """,
                    template.code(),
                    template.channel().name(),
                    template.locale(),
                    template.subject(),
                    template.body(),
                    template.status(),
                    template.id(),
                    template.instId()) == 1;
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("NOTIFICATION_TEMPLATE_DUPLICATE",
                    "A notification template already exists for code " + template.code()
                            + ", channel " + template.channel() + " and locale "
                            + template.locale(), exception);
        }
    }

    public boolean delete(String id, String instId) {
        return jdbcTemplate.update(
                "delete from brainid_notification_template where id = ? and instid = ?",
                id,
                instId) == 1;
    }

    private static NotificationTemplate mapRow(ResultSet resultSet, int rowNumber)
            throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new NotificationTemplate(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("code"),
                NotificationChannel.valueOf(resultSet.getString("channel")),
                resultSet.getString("locale"),
                resultSet.getString("subject"),
                resultSet.getString("body"),
                resultSet.getInt("status"),
                resultSet.getString("createdby"),
                createdDate == null ? null : createdDate.toInstant());
    }
}