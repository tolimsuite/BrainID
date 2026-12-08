package cn.tolim.brainid.core.lifecycle.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.lifecycle")
public record LifecycleProperties(@DefaultValue Password password) {

    public record Password(
            @DefaultValue("90d") Duration maxAge,
            @DefaultValue("5") int historyLength) {
    }
}