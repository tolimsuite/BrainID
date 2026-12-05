package cn.tolim.brainid.communal.data.event;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcWebhookDeliveryRepository implements WebhookDeliveryRepository {

    private static final String COLUMNS =
            "id, instid, subscriptionid, eventid, status, attempts, lasterror, nextattempt, "
                    + "createddate, delivereddate";

    private static final Duration CLAIM_LEASE = Duration.ofMinutes(5);

    private final JdbcTemplate jdbcTemplate;

    public JdbcWebhookDeliveryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(WebhookDelivery delivery) {
        jdbcTemplate.update("""
                insert into brainid_webhook_delivery
                    (id, instid, subscriptionid, eventid, status, attempts, lasterror, nextattempt,
                     createddate, delivereddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                delivery.id(),
                delivery.instId(),
                delivery.subscriptionId(),
                delivery.eventId(),
                delivery.status().name(),
                delivery.attempts(),
                delivery.lastError(),
                timestamp(delivery.nextAttempt()),
                timestamp(delivery.createdDate()),
                timestamp(delivery.deliveredDate()));
    }

    @Override
    public List<WebhookDelivery> claimDue(Instant now, int limit) {
        // The claim is atomic per row: a second dispatcher only sees rows this one did not take.
        return jdbcTemplate.query("""
                update brainid_webhook_delivery
                   set status = 'IN_PROGRESS', nextattempt = ?
                 where id in (
                       select id from brainid_webhook_delivery
                        where status in ('PENDING', 'FAILED')
                          and (nextattempt is null or nextattempt <= ?)
                        order by createddate, id
                        limit ?
                          for update skip locked)
                returning """ + COLUMNS,
                mapper(),
                Timestamp.from(claimLeaseUntil(now)),
                Timestamp.from(now),
                limit);
    }

    @Override
    public int releaseExpiredClaims(Instant now) {
        // A row stays claimed until the lease expires, so a crashed dispatcher cannot lose it.
        return jdbcTemplate.update("""
                update brainid_webhook_delivery
                   set status = 'FAILED', nextattempt = ?
                 where status = 'IN_PROGRESS' and nextattempt <= ?
                """, Timestamp.from(now), Timestamp.from(now));
    }

    @Override
    public List<WebhookDelivery> pageByEvent(String instId, String eventId, int limit,
                                             int offset) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_webhook_delivery"
                        + " where instid = ? and eventid = ?"
                        + " order by createddate desc, id limit ? offset ?",
                mapper(),
                instId,
                eventId,
                limit,
                offset);
    }

    @Override
    public long countByEvent(String instId, String eventId) {
        Long total = jdbcTemplate.queryForObject(
                "select count(*) from brainid_webhook_delivery where instid = ? and eventid = ?",
                Long.class,
                instId,
                eventId);
        return total == null ? 0L : total;
    }

    @Override
    public void markDelivered(String id, Instant deliveredAt) {
        jdbcTemplate.update("""
                update brainid_webhook_delivery
                   set status = 'SUCCESS', attempts = attempts + 1, lasterror = null,
                       nextattempt = null, delivereddate = ?
                 where id = ?
                """, Timestamp.from(deliveredAt), id);
    }

    @Override
    public void markFailed(String id, int attempts, String lastError, Instant nextAttempt) {
        jdbcTemplate.update("""
                update brainid_webhook_delivery
                   set status = 'FAILED', attempts = ?, lasterror = ?, nextattempt = ?
                 where id = ?
                """, attempts, lastError, Timestamp.from(nextAttempt), id);
    }

    @Override
    public void markDead(String id, int attempts, String lastError) {
        jdbcTemplate.update("""
                update brainid_webhook_delivery
                   set status = 'DEAD', attempts = ?, lasterror = ?, nextattempt = null
                 where id = ?
                """, attempts, lastError, id);
    }

    private static Timestamp timestamp(Instant value) {
        return value == null ? null : Timestamp.from(value);
    }

    private static Instant claimLeaseUntil(Instant now) {
        return now.plus(CLAIM_LEASE);
    }

    private static RowMapper<WebhookDelivery> mapper() {
        return (resultSet, rowNumber) -> new WebhookDelivery(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("subscriptionid"),
                resultSet.getString("eventid"),
                DeliveryStatus.valueOf(resultSet.getString("status")),
                resultSet.getInt("attempts"),
                resultSet.getString("lasterror"),
                instant(resultSet.getTimestamp("nextattempt")),
                instant(resultSet.getTimestamp("createddate")),
                instant(resultSet.getTimestamp("delivereddate")));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}