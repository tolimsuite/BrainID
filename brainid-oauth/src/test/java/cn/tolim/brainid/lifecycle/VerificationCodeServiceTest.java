package cn.tolim.brainid.lifecycle;

import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VerificationCodeServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-05T09:00:00Z");
    private static final String USER_ID = "user-1";
    private static final String DESTINATION = "alice@example.com";

    private final FakeVerificationCodeStore store = new FakeVerificationCodeStore();
    private final RecordingAttemptRecorder attemptRecorder = new RecordingAttemptRecorder(store);
    private final FakeRateLimiter rateLimiter = new FakeRateLimiter();
    private final MutableClock clock = new MutableClock(NOW);
    private final VerificationCodeService service = new VerificationCodeService(
            store, attemptRecorder, rateLimiter, new PrefixPasswordEncoder(), clock);

    @Test
    void storesOnlyTheHashOfTheIssuedCodeWithAFiveMinuteExpiry() {
        VerificationCodeService.IssuedCode issued = service.issue(
                "inst-1", USER_ID, VerificationChannel.EMAIL, DESTINATION);

        assertThat(issued.code()).hasSize(6).containsOnlyDigits();
        assertThat(issued.expires()).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
        VerificationCode stored = store.latest();
        assertThat(stored.codeHash())
                .isEqualTo("hash:" + issued.code())
                .isNotEqualTo(issued.code());
        assertThat(stored.destination()).isEqualTo(DESTINATION);
        assertThat(stored.purpose()).isEqualTo(VerificationCodeService.PURPOSE_VERIFY);
        assertThat(stored.consumed()).isFalse();
        assertThat(stored.attempts()).isZero();
    }

    @Test
    void changeCodesAreOnlyAcceptedByTheChangeVerification() {
        VerificationCodeService.IssuedCode issued = service.issueChange(
                "inst-1", USER_ID, VerificationChannel.EMAIL, DESTINATION);

        assertThatThrownBy(() -> service.verify(
                USER_ID, VerificationChannel.EMAIL, DESTINATION, issued.code()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("invalid");

        service.verifyChange(USER_ID, VerificationChannel.EMAIL, DESTINATION, issued.code());

        assertThat(store.latest().consumed()).isTrue();
    }

    @Test
    void consumesTheCodeAfterTheFirstSuccessfulVerification() {
        VerificationCodeService.IssuedCode issued = service.issue(
                "inst-1", USER_ID, VerificationChannel.EMAIL, DESTINATION);

        service.verify(USER_ID, VerificationChannel.EMAIL, issued.code());

        assertThat(store.latest().consumed()).isTrue();
        assertThatThrownBy(() -> service.verify(
                USER_ID, VerificationChannel.EMAIL, issued.code()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("invalid");
    }

    @Test
    void rejectsACodeAfterItExpired() {
        VerificationCodeService.IssuedCode issued = service.issue(
                "inst-1", USER_ID, VerificationChannel.EMAIL, DESTINATION);
        clock.advance(Duration.ofMinutes(6));

        assertThatThrownBy(() -> service.verify(
                USER_ID, VerificationChannel.EMAIL, issued.code()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void rejectsTheCodeAfterFiveFailedAttempts() {
        VerificationCodeService.IssuedCode issued = service.issue(
                "inst-1", USER_ID, VerificationChannel.EMAIL, DESTINATION);
        String wrongCode = issued.code().equals("000000") ? "111111" : "000000";

        for (int attempt = 0; attempt < VerificationCodeService.MAX_ATTEMPTS; attempt++) {
            assertThatThrownBy(() -> service.verify(
                    USER_ID, VerificationChannel.EMAIL, wrongCode))
                    .isInstanceOf(ValidationException.class)
                    .hasMessageContaining("invalid");
        }

        assertThat(store.latest().attempts())
                .isEqualTo(VerificationCodeService.MAX_ATTEMPTS);
        assertThatThrownBy(() -> service.verify(
                USER_ID, VerificationChannel.EMAIL, issued.code()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("attempts");
    }

    @Test
    void failedAttemptsPersistThroughTheIndependentRecorder() {
        VerificationCodeService.IssuedCode issued = service.issue(
                "inst-1", USER_ID, VerificationChannel.EMAIL, DESTINATION);
        String wrongCode = issued.code().equals("000000") ? "111111" : "000000";

        for (int attempt = 0; attempt < VerificationCodeService.MAX_ATTEMPTS; attempt++) {
            assertThatThrownBy(() -> service.verify(
                    USER_ID, VerificationChannel.EMAIL, wrongCode))
                    .isInstanceOf(ValidationException.class);
        }

        assertThat(attemptRecorder.recorded()).hasSize(VerificationCodeService.MAX_ATTEMPTS);
        assertThat(store.latest().attempts())
                .isEqualTo(VerificationCodeService.MAX_ATTEMPTS);
        assertThatThrownBy(() -> service.verify(
                USER_ID, VerificationChannel.EMAIL, issued.code()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Too many verification attempts");
    }

    @Test
    void rejectsASecondSendWithinSixtySeconds() {
        rateLimiter.allowed = false;

        assertThatThrownBy(() -> service.issue(
                "inst-1", USER_ID, VerificationChannel.EMAIL, DESTINATION))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("recently");
        assertThat(store.codes).isEmpty();
    }

    @Test
    void keepsCodesOfDifferentChannelsApart() {
        VerificationCodeService.IssuedCode emailCode = service.issue(
                "inst-1", USER_ID, VerificationChannel.EMAIL, DESTINATION);
        VerificationCodeService.IssuedCode mobileCode = service.issue(
                "inst-1", USER_ID, VerificationChannel.MOBILE, "13800000000");

        service.verify(USER_ID, VerificationChannel.EMAIL, emailCode.code());

        assertThatThrownBy(() -> service.verify(
                USER_ID, VerificationChannel.EMAIL, mobileCode.code()))
                .isInstanceOf(ValidationException.class);
        service.verify(USER_ID, VerificationChannel.MOBILE, mobileCode.code());
    }

    @Test
    void verifiesOnlyTheCodeIssuedForTheRequestedDestination() {
        VerificationCodeService.IssuedCode issued = service.issue(
                "inst-1", USER_ID, VerificationChannel.EMAIL, DESTINATION);

        assertThatThrownBy(() -> service.verify(USER_ID, VerificationChannel.EMAIL,
                "other@example.com", issued.code()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("invalid");

        service.verify(USER_ID, VerificationChannel.EMAIL, DESTINATION, issued.code());

        assertThat(store.latest().consumed()).isTrue();
    }

    private static VerificationCode copy(VerificationCode code, boolean consumed, int attempts) {
        return new VerificationCode(
                code.id(),
                code.instId(),
                code.userId(),
                code.type(),
                code.destination(),
                code.codeHash(),
                code.purpose(),
                code.expires(),
                consumed,
                attempts,
                code.createdDate());
    }

    private static final class PrefixPasswordEncoder implements PasswordEncoder {

        @Override
        public String encode(CharSequence rawPassword) {
            return "hash:" + rawPassword;
        }

        @Override
        public boolean matches(CharSequence rawPassword, String encodedPassword) {
            return encodedPassword != null && encodedPassword.equals("hash:" + rawPassword);
        }
    }

    private static final class RecordingAttemptRecorder extends VerificationAttemptRecorder {

        private final List<String> recordedIds = new ArrayList<>();

        private RecordingAttemptRecorder(VerificationCodeStore store) {
            super(store);
        }

        @Override
        public void record(String verificationCodeId) {
            recordedIds.add(verificationCodeId);
            super.record(verificationCodeId);
        }

        private List<String> recorded() {
            return List.copyOf(recordedIds);
        }
    }

    private static final class FakeVerificationCodeStore implements VerificationCodeStore {

        private final Map<String, VerificationCode> codes = new LinkedHashMap<>();

        VerificationCode latest() {
            return codes.values().stream()
                    .reduce((first, second) -> second)
                    .orElseThrow();
        }

        @Override
        public void insert(VerificationCode code) {
            codes.put(code.id(), code);
        }

        @Override
        public Optional<VerificationCode> findLatestPending(String userId,
                                                            VerificationChannel type,
                                                            String purpose) {
            return codes.values().stream()
                    .filter(code -> code.userId().equals(userId))
                    .filter(code -> code.type() == type)
                    .filter(code -> code.purpose().equals(purpose))
                    .filter(code -> !code.consumed())
                    .reduce((first, second) -> second);
        }

        @Override
        public Optional<VerificationCode> findLatestPending(String userId,
                                                            VerificationChannel type,
                                                            String destination,
                                                            String purpose) {
            return codes.values().stream()
                    .filter(code -> code.userId().equals(userId))
                    .filter(code -> code.type() == type)
                    .filter(code -> code.destination().equals(destination))
                    .filter(code -> code.purpose().equals(purpose))
                    .filter(code -> !code.consumed())
                    .reduce((first, second) -> second);
        }

        @Override
        public void incrementAttempts(String id) {
            VerificationCode code = codes.get(id);
            codes.put(id, copy(code, code.consumed(), code.attempts() + 1));
        }

        @Override
        public boolean consume(String id) {
            VerificationCode code = codes.get(id);
            if (code.consumed()) {
                return false;
            }
            codes.put(id, copy(code, true, code.attempts()));
            return true;
        }
    }

    private static final class FakeRateLimiter implements OtpRateLimiter {

        private boolean allowed = true;

        @Override
        public boolean tryAcquire(String scope, String key, int maxAttempts, int windowSeconds) {
            return allowed;
        }

        @Override
        public void reset(String scope, String key) {
        }
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            this.instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}