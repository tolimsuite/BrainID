package cn.tolim.brainid.notify.email;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.notify.email")
public record EmailNotificationProperties(
        String from,
        @DefaultValue("BrainID notification") String defaultSubject) {

    public EmailNotificationProperties {
        if (from == null || from.isBlank()) {
            throw new IllegalArgumentException("brainid.notify.email.from must not be blank");
        }
    }
}