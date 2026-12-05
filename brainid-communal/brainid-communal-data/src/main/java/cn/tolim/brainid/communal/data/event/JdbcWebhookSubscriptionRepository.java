package cn.tolim.brainid.communal.data.event;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcWebhookSubscriptionRepository implements WebhookSubscriptionRepository {

    private static final String COLUMNS =
            "id, instid, name, url, secret, eventtypes, status, createdby, createddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcWebhookSubscriptionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(WebhookSubscription subscription) {
        jdbcTemplate.update("""
                insert into brainid_webhook_subscription
                    (id, instid, name, url, secret, eventtypes, status, createdby, createddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                subscription.id(),
                subscription.instId(),
                subscription.name(),
                subscription.url(),
                subscription.secret(),
                subscription.eventTypes(),
                subscription.status(),
                subscription.createdBy(),
                Timestamp.from(subscription.createdDate()));
    }

    @Override
    public WebhookSubscription findById(String instId, String id) {
        List<WebhookSubscription> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_webhook_subscription"
                        + " where instid = ? and id = ?",
                mapper(),
                instId,
                id);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    @Override
    public boolean update(WebhookSubscription subscription) {
        return jdbcTemplate.update("""
                update brainid_webhook_subscription
                   set name = ?, url = ?, secret = ?, eventtypes = ?
                 where instid = ? and id = ?
                """,
                subscription.name(),
                subscription.url(),
                subscription.secret(),
                subscription.eventTypes(),
                subscription.instId(),
                subscription.id()) == 1;
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(
                "delete from brainid_webhook_subscription where instid = ? and id = ?",
                instId,
                id) == 1;
    }

    @Override
    public List<WebhookSubscription> page(String instId, int limit, int offset) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_webhook_subscription"
                        + " where instid = ? order by createddate desc, id limit ? offset ?",
                mapper(),
                instId,
                limit,
                offset);
    }

    @Override
    public long count(String instId) {
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from brainid_webhook_subscription where instid = ?",
                Long.class,
                instId);
        return total == null ? 0L : total;
    }

    @Override
    public List<WebhookSubscription> active(String instId) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_webhook_subscription"
                        + " where instid = ? and status = ?",
                mapper(),
                instId,
                WebhookSubscription.ACTIVE);
    }

    private static RowMapper<WebhookSubscription> mapper() {
        return (resultSet, rowNumber) -> new WebhookSubscription(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                resultSet.getString("url"),
                resultSet.getString("secret"),
                resultSet.getString("eventtypes"),
                resultSet.getInt("status"),
                resultSet.getString("createdby"),
                createdDate(resultSet));
    }

    private static Instant createdDate(ResultSet resultSet) throws SQLException {
        Timestamp timestamp = resultSet.getTimestamp("createddate");
        return timestamp == null ? null : timestamp.toInstant();
    }
}