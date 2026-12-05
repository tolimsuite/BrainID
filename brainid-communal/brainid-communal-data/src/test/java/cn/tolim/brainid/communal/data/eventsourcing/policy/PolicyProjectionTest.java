package cn.tolim.brainid.communal.data.eventsourcing.policy;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PolicyProjectionTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-02-01T10:00:00Z");

    private final RecordingJdbcTemplate jdbcTemplate = new RecordingJdbcTemplate();
    private final PolicyProjection projection = new PolicyProjection(jdbcTemplate);

    @Test
    void addedEventUpsertsTheFullRuleRow() {
        projection.apply(event(1L, "POLICY_ADDED"));

        assertThat(jdbcTemplate.calls()).singleElement().satisfies(call -> {
            assertThat(call.sql()).startsWith("insert into brainid_policy");
            assertThat(call.args()).containsExactly("rule-1", "inst-1", "p", "user:sara",
                    "brainid", "app-1", "read", "allow", null, "level > 2", "admin-1");
        });
    }

    @Test
    void importedEventUpsertsTheRuleRow() {
        projection.apply(event(2L, "POLICY_IMPORTED"));

        assertThat(jdbcTemplate.calls()).singleElement()
                .satisfies(call -> assertThat(call.sql())
                        .contains("on conflict (id) do update set"));
    }

    @Test
    void deletedEventRemovesTheRule() {
        projection.apply(event(3L, "POLICY_DELETED"));

        assertThat(jdbcTemplate.calls()).singleElement().satisfies(call -> {
            assertThat(call.sql()).startsWith("delete from brainid_policy");
            assertThat(call.args()).containsExactly("inst-1", "rule-1");
        });
    }

    @Test
    void duplicateRuleIsReportedAsAConflict() {
        jdbcTemplate.failNextInsert();

        assertThatThrownBy(() -> projection.apply(event(4L, "POLICY_ADDED")))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_RULE_CONFLICT"));
    }

    @Test
    void unknownEventTypeFailsLoudly() {
        assertThatThrownBy(() -> projection.apply(event(5L, "POLICY_CHANGED")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("POLICY_CHANGED");
    }

    @Test
    void projectionIsNamespacedToThePolicyAggregate() {
        assertThat(projection.name()).isEqualTo("policy-read-model");
        assertThat(projection.supports("policy")).isTrue();
        assertThat(projection.supports("group")).isFalse();
    }

    private static DomainEvent event(long seq, String eventType) {
        PolicyState state = new PolicyState("rule-1", "p", "user:sara", "brainid", "app-1",
                "read", "allow", null, "level > 2", "admin-1");
        return new DomainEvent("event-" + seq, seq, "inst-1", "policy", "rule-1", seq, eventType,
                EventJson.write(state.toPayload()), null, "admin-1", "admin", OCCURRED_AT);
    }

    private record Call(String sql, Object[] args) {
    }

    private static final class RecordingJdbcTemplate extends JdbcTemplate {

        private final List<Call> calls = new ArrayList<>();
        private boolean failNextInsert;

        void failNextInsert() {
            failNextInsert = true;
        }

        List<Call> calls() {
            return List.copyOf(calls);
        }

        @Override
        public int update(String sql, Object... args) {
            if (failNextInsert && sql.startsWith("insert")) {
                failNextInsert = false;
                throw new DuplicateKeyException("duplicate rule");
            }
            calls.add(new Call(sql, args));
            return 1;
        }
    }
}