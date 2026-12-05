package cn.tolim.brainid.mgpt.sync;

import cn.tolim.brainid.communal.data.syncclient.ScimResourceType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChangeNotificationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void parsesTheNotificationPublishedByTheTrigger() {
        ChangeNotification notification = ChangeNotification.parse(objectMapper,
                "{\"table\":\"brainid_userinfo\",\"op\":\"INSERT\",\"id\":\"user-1\","
                        + "\"instid\":\"1\"}");

        assertThat(notification)
                .isEqualTo(new ChangeNotification("brainid_userinfo", "INSERT", "user-1", "1"));
    }

    @Test
    void rejectsAPayloadWithoutTheInstitution() {
        assertThatThrownBy(() -> ChangeNotification.parse(objectMapper,
                "{\"table\":\"brainid_userinfo\",\"op\":\"UPDATE\",\"id\":\"user-1\"}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("instid");
    }

    @Test
    void rejectsAPayloadThatIsNotJson() {
        assertThatThrownBy(() -> ChangeNotification.parse(objectMapper, "not-json"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not valid JSON");
    }

    @Test
    void batchesNotificationsThatArriveInsideTheDebounceWindow() {
        ChangeBatchAccumulator accumulator = new ChangeBatchAccumulator(Duration.ofMillis(500));
        ChangeNotification first =
                new ChangeNotification("brainid_userinfo", "INSERT", "user-1", "1");
        ChangeNotification second =
                new ChangeNotification("brainid_groups", "UPDATE", "group-1", "1");

        accumulator.add(first, 0L);
        accumulator.add(second, 300_000_000L);

        assertThat(accumulator.drainIfDue(799_000_000L)).isEmpty();
        assertThat(accumulator.drainIfDue(800_000_000L)).containsExactly(first, second);
        assertThat(accumulator.drainIfDue(1_800_000_000L)).isEmpty();
    }

    @Test
    void keepsOneEntryForRepeatedChangesOfTheSameRow() {
        ChangeBatchAccumulator accumulator = new ChangeBatchAccumulator(Duration.ofMillis(500));
        ChangeNotification insert =
                new ChangeNotification("brainid_userinfo", "INSERT", "user-1", "1");
        ChangeNotification update =
                new ChangeNotification("brainid_userinfo", "UPDATE", "user-1", "1");

        accumulator.add(insert, 0L);
        accumulator.add(update, 10_000_000L);

        assertThat(accumulator.drainIfDue(600_000_000L)).containsExactly(insert);
    }

    @Test
    void reportsTheRemainingDebounceTime() {
        ChangeBatchAccumulator accumulator = new ChangeBatchAccumulator(Duration.ofMillis(500));

        assertThat(accumulator.millisUntilDue(0L)).isEqualTo(Long.MAX_VALUE);

        accumulator.add(new ChangeNotification("brainid_userinfo", "INSERT", "user-1", "1"), 0L);

        assertThat(accumulator.millisUntilDue(0L)).isEqualTo(500);
        assertThat(accumulator.millisUntilDue(499_000_000L)).isEqualTo(1);
        assertThat(accumulator.millisUntilDue(600_000_000L)).isZero();
    }

    @Test
    void plansScimResourcesForEveryPublishedTable() {
        assertThat(SyncChangeTables.scimResources("brainid_userinfo"))
                .containsExactly(ScimResourceType.USERS);
        assertThat(SyncChangeTables.scimResources("brainid_organizations"))
                .containsExactly(ScimResourceType.USERS);
        assertThat(SyncChangeTables.scimResources("brainid_org_domains"))
                .containsExactly(ScimResourceType.USERS);
        assertThat(SyncChangeTables.scimResources("brainid_groups"))
                .containsExactly(ScimResourceType.USERS, ScimResourceType.GROUPS);
        assertThat(SyncChangeTables.scimResources("brainid_group_member"))
                .containsExactly(ScimResourceType.USERS, ScimResourceType.GROUPS);
        assertThat(SyncChangeTables.scimResources("brainid_policy")).isEmpty();
        assertThat(SyncChangeTables.affectsPolicy("brainid_policy")).isTrue();
        assertThat(SyncChangeTables.affectsPolicy("brainid_userinfo")).isFalse();
    }
}