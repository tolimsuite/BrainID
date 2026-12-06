package cn.tolim.brainid.communal.data.siem;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class SiemDispatcherTest {

    private static final Instant FIRST = Instant.parse("2026-02-01T10:00:00Z");

    private static final Instant SECOND = FIRST.plusSeconds(60);

    private static final Instant THIRD = FIRST.plusSeconds(120);

    private final FakeTargetRepository targets = new FakeTargetRepository();

    private final FakeCheckpointRepository checkpoints = new FakeCheckpointRepository();

    private final FakeEventReader events = new FakeEventReader();

    private final RecordingSender sender = new RecordingSender();

    private final SiemDispatcher dispatcher =
            new SiemDispatcher(targets, checkpoints, events, sender);

    @Test
    void advancesTheCheckpointPastEveryDeliveredEvent() {
        SiemTarget target = target();
        targets.targets = List.of(target);
        events.events = List.of(event("event-1", "{\"user\":\"a\"}", FIRST),
                event("event-2", "{\"user\":\"b\"}", SECOND));

        int sent = dispatcher.dispatch();

        assertThat(sent).isEqualTo(2);
        assertThat(sender.messages).hasSize(2);
        assertThat(checkpoints.lastEventId(target)).isEqualTo("event-2");
        assertThat(checkpoints.lastCreatedDate(target)).isEqualTo(SECOND);
    }

    @Test
    void keepsTheCheckpointBeforeAFailedEventAndResendsItOnTheNextRun() {
        SiemTarget target = target();
        targets.targets = List.of(target);
        events.events = List.of(event("event-1", "{\"user\":\"a\"}", FIRST),
                event("event-2", "{\"user\":\"b\"}", SECOND),
                event("event-3", "{\"user\":\"c\"}", THIRD));
        sender.failingMarker = "\"eventId\":\"event-2\"";

        int firstRun = dispatcher.dispatch();

        assertThat(firstRun).isEqualTo(1);
        assertThat(checkpoints.lastEventId(target)).isEqualTo("event-1");
        assertThat(checkpoints.lastCreatedDate(target)).isEqualTo(FIRST);

        sender.failingMarker = null;
        int secondRun = dispatcher.dispatch();

        assertThat(secondRun).isEqualTo(2);
        assertThat(sender.messages).hasSize(3);
        assertThat(checkpoints.lastEventId(target)).isEqualTo("event-3");
        assertThat(checkpoints.lastCreatedDate(target)).isEqualTo(THIRD);
    }

    @Test
    void holdsTheCheckpointWhenAPayloadCannotBeFormatted() {
        SiemTarget target = target();
        targets.targets = List.of(target);
        events.events = List.of(event("event-1", "{\"user\":\"a\"}", FIRST),
                event("event-2", "{broken", SECOND));

        int sent = dispatcher.dispatch();

        assertThat(sent).isEqualTo(1);
        assertThat(sender.messages).hasSize(1);
        assertThat(checkpoints.lastEventId(target)).isEqualTo("event-1");
    }

    @Test
    void skipsTargetsThatHaveNoNewEvents() {
        targets.targets = List.of(target());
        events.events = List.of();

        assertThat(dispatcher.dispatch()).isZero();
        assertThat(sender.messages).isEmpty();
    }

    private static SiemTarget target() {
        return new SiemTarget("target-1", "inst-1", "primary-siem", "siem.example.com", 514,
                SiemProtocol.UDP, SiemFormat.RFC5424, 1, false, SiemTarget.ACTIVE, "admin", FIRST);
    }

    private static SiemEvent event(String id, String payload, Instant occurredDate) {
        return new SiemEvent(id, "inst-1", null, "admin", "admin", "USER_CREATED", "user",
                "user-1", payload, occurredDate);
    }

    private static final class FakeTargetRepository implements SiemTargetRepository {

        private List<SiemTarget> targets = List.of();

        @Override
        public List<SiemTarget> active() {
            return targets;
        }

        @Override
        public void insert(SiemTarget target) {
            throw new UnsupportedOperationException("insert is not used by the dispatcher");
        }

        @Override
        public Optional<SiemTarget> find(String instId, String id) {
            throw new UnsupportedOperationException("find is not used by the dispatcher");
        }

        @Override
        public boolean update(SiemTarget target) {
            throw new UnsupportedOperationException("update is not used by the dispatcher");
        }

        @Override
        public boolean delete(String instId, String id) {
            throw new UnsupportedOperationException("delete is not used by the dispatcher");
        }

        @Override
        public List<SiemTarget> page(String instId, int limit, int offset) {
            throw new UnsupportedOperationException("page is not used by the dispatcher");
        }

        @Override
        public long count(String instId) {
            throw new UnsupportedOperationException("count is not used by the dispatcher");
        }
    }

    private static final class FakeEventReader implements SiemEventReader {

        private List<SiemEvent> events = List.of();

        @Override
        public List<SiemEvent> after(String instId, Instant lastCreatedDate, String lastEventId,
                                     int limit) {
            return events.stream()
                    .filter(event -> instId.equals(event.instId()))
                    .filter(event -> lastCreatedDate == null || lastEventId == null
                            || event.occurredDate().isAfter(lastCreatedDate)
                            || event.occurredDate().equals(lastCreatedDate)
                            && event.id().compareTo(lastEventId) > 0)
                    .limit(limit)
                    .toList();
        }
    }

    private static final class FakeCheckpointRepository implements SiemCheckpointRepository {

        private final Map<String, SiemCheckpoint> rows = new HashMap<>();

        @Override
        public Optional<SiemCheckpoint> find(String instId, String targetId) {
            return Optional.ofNullable(rows.get(key(instId, targetId)));
        }

        @Override
        public void advance(String instId, String targetId, String eventId,
                            Instant occurredDate) {
            rows.put(key(instId, targetId), new SiemCheckpoint(key(instId, targetId), instId,
                    targetId, eventId, occurredDate));
        }

        @Override
        public void deleteByTarget(String instId, String targetId) {
            rows.remove(key(instId, targetId));
        }

        private String lastEventId(SiemTarget target) {
            SiemCheckpoint checkpoint = rows.get(key(target.instId(), target.id()));
            return checkpoint == null ? null : checkpoint.lastEventId();
        }

        private Instant lastCreatedDate(SiemTarget target) {
            SiemCheckpoint checkpoint = rows.get(key(target.instId(), target.id()));
            return checkpoint == null ? null : checkpoint.lastCreatedDate();
        }

        private static String key(String instId, String targetId) {
            return instId + '|' + targetId;
        }
    }

    private static final class RecordingSender implements SiemSender {

        private final List<String> messages = new ArrayList<>();

        private String failingMarker;

        @Override
        public Result send(SiemTarget target, String message) {
            if (failingMarker != null && message.contains(failingMarker)) {
                return Result.failure("collector unavailable");
            }
            messages.add(message);
            return Result.success();
        }
    }
}