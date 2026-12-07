package cn.tolim.brainid.lifecycle;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class VerificationAttemptRecorderTest {

    private final RecordingStore store = new RecordingStore();

    private final VerificationAttemptRecorder recorder = new VerificationAttemptRecorder(store);

    @Test
    void recordsTheAttemptOnTheStore() {
        recorder.record("code-1");

        assertThat(store.incrementedId).isEqualTo("code-1");
    }

    @Test
    void commitsTheAttemptInItsOwnTransaction() throws NoSuchMethodException {
        Method record = VerificationAttemptRecorder.class.getMethod("record", String.class);

        Transactional transactional = AnnotationUtils.findAnnotation(record, Transactional.class);

        assertThat(transactional).isNotNull();
        assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
    }

    private static final class RecordingStore implements VerificationCodeStore {

        private String incrementedId;

        @Override
        public void insert(VerificationCode code) {
            throw new UnsupportedOperationException("insert is not expected");
        }

        @Override
        public Optional<VerificationCode> findLatestPending(String userId, VerificationChannel type,
                                                            String purpose) {
            return Optional.empty();
        }

        @Override
        public Optional<VerificationCode> findLatestPending(String userId, VerificationChannel type,
                                                            String destination, String purpose) {
            return Optional.empty();
        }

        @Override
        public void incrementAttempts(String id) {
            this.incrementedId = id;
        }

        @Override
        public boolean consume(String id) {
            throw new UnsupportedOperationException("consume is not expected");
        }
    }
}