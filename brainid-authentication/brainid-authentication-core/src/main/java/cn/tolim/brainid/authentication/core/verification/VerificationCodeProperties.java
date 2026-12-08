package cn.tolim.brainid.authentication.core.verification;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

// digits and ttl stay in brainid.authn.verification-code; these settings only add attempt and send controls
@ConfigurationProperties(prefix = "brainid.authentication.code")
public record VerificationCodeProperties(
        @DefaultValue("5") int maxAttempts,
        @DefaultValue("60s") Duration resendCooldown,
        @DefaultValue("10") int maxRequests,
        @DefaultValue("1h") Duration requestWindow) {

    public VerificationCodeProperties {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException(
                    "brainid.authentication.code.max-attempts must be at least 1 but was " + maxAttempts);
        }
        if (resendCooldown == null || resendCooldown.isZero() || resendCooldown.isNegative()
                || resendCooldown.toMillis() < 1) {
            throw new IllegalArgumentException(
                    "brainid.authentication.code.resend-cooldown must be at least 1 millisecond but was "
                            + resendCooldown);
        }
        if (maxRequests < 1) {
            throw new IllegalArgumentException(
                    "brainid.authentication.code.max-requests must be at least 1 but was " + maxRequests);
        }
        if (requestWindow == null || requestWindow.isZero() || requestWindow.isNegative()
                || requestWindow.toMillis() < 1) {
            throw new IllegalArgumentException(
                    "brainid.authentication.code.request-window must be at least 1 millisecond but was "
                            + requestWindow);
        }
    }
}