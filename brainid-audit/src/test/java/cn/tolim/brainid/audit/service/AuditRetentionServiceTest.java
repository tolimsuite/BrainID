package cn.tolim.brainid.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditEventDraft;
import cn.tolim.brainid.audit.repository.AuditEventRepository;
import cn.tolim.brainid.audit.repository.AuditQuery;
import org.junit.jupiter.api.Test;

class AuditRetentionServiceTest {

    private static final Instant CUTOFF = Instant.parse("2026-01-02T03:00:00Z");

    private final RecordingRepository repository = new RecordingRepository();
    private final AuditRetentionService retentionService = new AuditRetentionService(repository);

    @Test
    void rejectsNullCutoff() {
        assertThatNullPointerException()
                .isThrownBy(() -> retentionService.purgeBefore(null))
                .withMessage("cutoff must not be null");
    }

    @Test
    void returnsThePurgedCountAndPassesTheCutoffThrough() {
        repository.purged = 4;

        int purged = retentionService.purgeBefore(CUTOFF);

        assertThat(purged).isEqualTo(4);
        assertThat(repository.lastCutoff).isEqualTo(CUTOFF);
    }

    private static final class RecordingRepository implements AuditEventRepository {

        private int purged;
        private Instant lastCutoff;

        @Override
        public AuditEvent append(AuditEventDraft draft) {
            throw new UnsupportedOperationException("append");
        }

        @Override
        public Optional<AuditEvent> find(long id) {
            throw new UnsupportedOperationException("find");
        }

        @Override
        public List<AuditEvent> search(AuditQuery query) {
            throw new UnsupportedOperationException("search");
        }

        @Override
        public long count(AuditQuery query) {
            throw new UnsupportedOperationException("count");
        }

        @Override
        public int purgeBefore(Instant cutoff) {
            lastCutoff = cutoff;
            return purged;
        }
    }
}