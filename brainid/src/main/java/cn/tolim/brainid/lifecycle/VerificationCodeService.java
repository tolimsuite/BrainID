package cn.tolim.brainid.lifecycle;

import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.util.text.StringGenerator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

@Service
public class VerificationCodeService {

    static final String PURPOSE_VERIFY = "VERIFY";
    static final String PURPOSE_CHANGE = "CHANGE";
    static final int CODE_TTL_MINUTES = 5;
    static final int MAX_ATTEMPTS = 5;
    public static final int RESEND_INTERVAL_SECONDS = 60;

    private static final int CODE_DIGITS = 6;
    private static final String SEND_SCOPE = "verification_code_send";

    private final VerificationCodeStore store;
    private final VerificationAttemptRecorder attemptRecorder;
    private final OtpRateLimiter otpRateLimiter;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public VerificationCodeService(VerificationCodeStore store,
                                   VerificationAttemptRecorder attemptRecorder,
                                   OtpRateLimiter otpRateLimiter,
                                   @Qualifier("passwordEncoder") PasswordEncoder passwordEncoder,
                                   Clock clock) {
        this.store = store;
        this.attemptRecorder = attemptRecorder;
        this.otpRateLimiter = otpRateLimiter;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public IssuedCode issue(String instId, String userId, VerificationChannel channel,
                            String destination) {
        return issue(instId, userId, channel, destination, PURPOSE_VERIFY);
    }

    public IssuedCode issueChange(String instId, String userId, VerificationChannel channel,
                                  String destination) {
        return issue(instId, userId, channel, destination, PURPOSE_CHANGE);
    }

    private IssuedCode issue(String instId, String userId, VerificationChannel channel,
                             String destination, String purpose) {
        if (!otpRateLimiter.tryAcquire(SEND_SCOPE,
                userId + ":" + channel.name() + ":" + purpose, 1,
                RESEND_INTERVAL_SECONDS)) {
            throw new ValidationException("VERIFICATION_RATE_LIMITED",
                    "A verification code was sent recently, please wait before retrying");
        }
        String code = new StringGenerator(StringGenerator.DEFAULT_CODE_NUMBER, CODE_DIGITS)
                .randomGenerate();
        Instant now = clock.instant();
        Instant expires = now.plus(CODE_TTL_MINUTES, ChronoUnit.MINUTES);
        store.insert(new VerificationCode(
                UUID.randomUUID().toString(),
                instId,
                userId,
                channel,
                destination,
                passwordEncoder.encode(code),
                purpose,
                expires,
                false,
                0,
                now));
        return new IssuedCode(code, expires);
    }

    public void verify(String userId, VerificationChannel channel, String code) {
        accept(store.findLatestPending(userId, channel, PURPOSE_VERIFY), code);
    }

    public void verify(String userId, VerificationChannel channel, String destination,
                       String code) {
        accept(store.findLatestPending(userId, channel, destination, PURPOSE_VERIFY), code);
    }

    public void verifyChange(String userId, VerificationChannel channel, String destination,
                             String code) {
        accept(store.findLatestPending(userId, channel, destination, PURPOSE_CHANGE), code);
    }

    private void accept(Optional<VerificationCode> pending, String code) {
        VerificationCode record = pending.orElseThrow(VerificationCodeService::invalidCode);
        if (!clock.instant().isBefore(record.expires())) {
            throw new ValidationException("VERIFICATION_CODE_EXPIRED",
                    "The verification code has expired");
        }
        if (record.attempts() >= MAX_ATTEMPTS) {
            throw new ValidationException("VERIFICATION_ATTEMPTS_EXCEEDED",
                    "Too many verification attempts, please request a new code");
        }
        if (!passwordEncoder.matches(code, record.codeHash())) {
            attemptRecorder.record(record.id());
            throw invalidCode();
        }
        if (!store.consume(record.id())) {
            throw new ValidationException("VERIFICATION_CODE_CONSUMED",
                    "The verification code has already been used");
        }
    }

    private static ValidationException invalidCode() {
        return new ValidationException("VERIFICATION_CODE_INVALID",
                "The verification code is invalid");
    }

    public record IssuedCode(String code, Instant expires) {
    }
}