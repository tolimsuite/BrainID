package cn.tolim.brainid.communal.data.eventsourcing;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

@Repository
public class JdbcProjectionFailureRepository implements ProjectionFailureRepository {

    private static final int ERROR_MAX_LENGTH = 1000;

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate requiresNew;

    public JdbcProjectionFailureRepository(JdbcTemplate jdbcTemplate,
                                           PlatformTransactionManager transactionManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.requiresNew = new TransactionTemplate(transactionManager);
        // The command transaction rolls back on failure, so the diagnostic commits on its own.
        this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public void record(String projector, String eventId, String error) {
        String message = error.length() > ERROR_MAX_LENGTH
                ? error.substring(0, ERROR_MAX_LENGTH) : error;
        requiresNew.executeWithoutResult(status -> jdbcTemplate.update(
                "insert into brainid_projection_failure (id, projector, eventid, error)"
                        + " values (?, ?, ?, ?)",
                UUID.randomUUID().toString(),
                projector,
                eventId,
                message));
    }
}