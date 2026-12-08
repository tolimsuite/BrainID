package cn.tolim.brainid.communal.event.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.event")
public record EventProperties(
        @DefaultValue("65536") int payloadMaxBytes,
        @DefaultValue("60s") Duration retryDelay) {

    public EventProperties {
        if (payloadMaxBytes < 1) {
            throw new IllegalArgumentException("brainid.event.payload-max-bytes must be positive");
        }
        if (retryDelay == null || retryDelay.isNegative() || retryDelay.isZero()) {
            throw new IllegalArgumentException("brainid.event.retry-delay must be positive");
        }
    }
}