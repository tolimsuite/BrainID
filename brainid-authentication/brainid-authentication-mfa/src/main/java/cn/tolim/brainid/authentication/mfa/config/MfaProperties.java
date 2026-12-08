package cn.tolim.brainid.authentication.mfa.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.mfa")
public record MfaProperties(@DefaultValue Totp totp, @DefaultValue WebAuthn webauthn) {

    public record Totp(
            @DefaultValue("BrainID") String issuer,
            @DefaultValue("1") int window,
            @DefaultValue("5") int enrollmentLimit) {
    }

    public record WebAuthn(
            String rpId,
            @DefaultValue("BrainID") String rpName,
            String origin,
            @DefaultValue("60s") Duration timeout,
            @DefaultValue("true") boolean userVerificationRequired,
            @DefaultValue("5m") Duration challengeTtl) {
    }
}