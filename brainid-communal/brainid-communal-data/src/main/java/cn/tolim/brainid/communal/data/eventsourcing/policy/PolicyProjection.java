package cn.tolim.brainid.communal.data.eventsourcing.policy;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import cn.tolim.brainid.communal.data.eventsourcing.Projection;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class PolicyProjection implements Projection {

    private static final String UPSERT_RULE = """
            insert into brainid_policy
                (id, instid, ptype, v0, v1, v2, v3, v4, v5, conditionexpr, createdby)
            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            on conflict (id) do update set
                ptype = excluded.ptype,
                v0 = excluded.v0,
                v1 = excluded.v1,
                v2 = excluded.v2,
                v3 = excluded.v3,
                v4 = excluded.v4,
                v5 = excluded.v5,
                conditionexpr = excluded.conditionexpr
            """;

    private static final String DELETE_RULE =
            "delete from brainid_policy where instid = ? and id = ?";

    private final JdbcTemplate jdbcTemplate;

    public PolicyProjection(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public String name() {
        return PolicyEvents.PROJECTION_NAME;
    }

    @Override
    public boolean supports(String aggregateType) {
        return PolicyEvents.AGGREGATE_TYPE.equals(aggregateType);
    }

    @Override
    public void apply(DomainEvent event) {
        switch (event.eventType()) {
            case PolicyEvents.POLICY_ADDED, PolicyEvents.POLICY_IMPORTED -> upsert(event);
            case PolicyEvents.POLICY_DELETED -> delete(event);
            default -> throw new IllegalStateException(
                    "Unsupported policy event type " + event.eventType());
        }
    }

    private void upsert(DomainEvent event) {
        PolicyState state = PolicyState.fromPayload(EventJson.readObject(event.payloadJson()));
        try {
            jdbcTemplate.update(UPSERT_RULE, state.id(), event.instId(), state.ptype(),
                    state.v0(), state.v1(), state.v2(), state.v3(), state.v4(), state.v5(),
                    state.conditionExpr(), state.createdBy());
        } catch (DuplicateKeyException exception) {
            // The rule uniqueness constraint still owns duplicate detection for management writes.
            throw new ConflictException("POLICY_RULE_CONFLICT",
                    "An identical policy rule already exists", exception);
        }
    }

    private void delete(DomainEvent event) {
        PolicyState state = PolicyState.fromPayload(EventJson.readObject(event.payloadJson()));
        jdbcTemplate.update(DELETE_RULE, event.instId(), state.id());
    }
}