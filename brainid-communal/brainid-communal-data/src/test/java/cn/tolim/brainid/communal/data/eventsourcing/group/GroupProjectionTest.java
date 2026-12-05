package cn.tolim.brainid.communal.data.eventsourcing.group;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.eventsourcing.DomainEvent;
import cn.tolim.brainid.communal.data.eventsourcing.EventJson;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GroupProjectionTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-02-01T10:00:00Z");

    private final RecordingJdbcTemplate jdbcTemplate = new RecordingJdbcTemplate();
    private final GroupProjection projection = new GroupProjection(jdbcTemplate);

    @Test
    void createdEventUpsertsTheFullGroupRow() {
        projection.apply(groupEvent(1L, "GROUP_CREATED"));

        assertThat(jdbcTemplate.calls()).singleElement().satisfies(call -> {
            assertThat(call.sql()).startsWith("insert into brainid_groups");
            assertThat(call.args()).containsExactly("group-1", "inst-1", "code-1", "Team",
                    "static", "org-1,org-2", "Description", 1, "parent-1",
                    "/parent-1/group-1/");
        });
    }

    @Test
    void updatedEventUpsertsWithTheSameRowShape() {
        projection.apply(groupEvent(2L, "GROUP_UPDATED"));

        assertThat(jdbcTemplate.calls()).singleElement()
                .satisfies(call -> assertThat(call.sql())
                        .contains("on conflict (id) do update set"));
    }

    @Test
    void deletedEventRemovesTheGroupAndItsMembers() {
        projection.apply(groupEvent(3L, "GROUP_DELETED"));

        assertThat(jdbcTemplate.calls()).hasSize(2);
        assertThat(jdbcTemplate.calls().getFirst().sql()).startsWith("delete from brainid_groups");
        assertThat(jdbcTemplate.calls().getFirst().args()).containsExactly("group-1", "inst-1");
        assertThat(jdbcTemplate.calls().getLast().sql())
                .startsWith("delete from brainid_group_member");
        assertThat(jdbcTemplate.calls().getLast().args()).containsExactly("group-1", "inst-1");
    }

    @Test
    void memberAddedEventInsertsARowKeyedByTheEventId() {
        projection.apply(memberEvent(7L, "GROUP_MEMBER_ADDED", "user-1", "USER"));

        assertThat(jdbcTemplate.calls()).singleElement().satisfies(call -> {
            assertThat(call.sql()).startsWith("insert into brainid_group_member");
            assertThat(call.args()).containsExactly("event-7", "group-1", "user-1", "USER",
                    "inst-1");
        });
    }

    @Test
    void memberRemovedEventDeletesByGroupMemberAndType() {
        projection.apply(memberEvent(8L, "GROUP_MEMBER_REMOVED", "user-1", "USER"));

        assertThat(jdbcTemplate.calls()).singleElement().satisfies(call -> {
            assertThat(call.sql()).startsWith("delete from brainid_group_member");
            assertThat(call.args()).containsExactly("group-1", "user-1", "USER", "inst-1");
        });
    }

    @Test
    void duplicateMemberIsReportedAsAConflict() {
        jdbcTemplate.failNextInsert();

        assertThatThrownBy(() -> projection.apply(
                memberEvent(10L, "GROUP_MEMBER_ADDED", "user-1", "USER")))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("GROUP_MEMBER_CONFLICT"));
    }

    @Test
    void unknownEventTypeFailsLoudly() {
        assertThatThrownBy(() -> projection.apply(groupEvent(9L, "GROUP_MERGED")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GROUP_MERGED");
    }

    @Test
    void projectionIsNamespacedToTheGroupAggregate() {
        assertThat(projection.name()).isEqualTo("group-read-model");
        assertThat(projection.supports("group")).isTrue();
        assertThat(projection.supports("policy")).isFalse();
    }

    private static DomainEvent groupEvent(long seq, String eventType) {
        GroupState state = new GroupState("group-1", "code-1", "Team", "static", "parent-1",
                "/parent-1/group-1/", "org-1,org-2", 1, "Description");
        return new DomainEvent("event-" + seq, seq, "inst-1", "group", "group-1", seq, eventType,
                EventJson.write(state.toPayload()), null, "admin-1", "admin", OCCURRED_AT);
    }

    private static DomainEvent memberEvent(long seq, String eventType, String memberId,
                                           String type) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("groupId", "group-1");
        payload.put("memberId", memberId);
        payload.put("type", type);
        return new DomainEvent("event-" + seq, seq, "inst-1", "group", "group-1", seq, eventType,
                EventJson.write(payload), null, "admin-1", "admin", OCCURRED_AT);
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
                throw new DuplicateKeyException("uk_brainid_group_member_groupid_memberid_type");
            }
            calls.add(new Call(sql, args));
            return 1;
        }
    }
}