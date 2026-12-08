package cn.tolim.brainid.core.authn.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.authn")
public record AuthnProperties(
        @DefaultValue Password password,
        @DefaultValue Lockout lockout,
        @DefaultValue VerificationCode verificationCode) {

    public record Password(@DefaultValue("12") int minLength, @DefaultValue("128") int maxLength) {
    }

    public record Lockout(@DefaultValue("5") int maxAttempts, @DefaultValue("15m") Duration window) {
    }

    public record VerificationCode(@DefaultValue("6") int digits, @DefaultValue("10m") Duration ttl) {
    }
}