package cn.tolim.brainid.authentication.email.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.authentication.email")
public record EmailCodeProperties(
        @DefaultValue("BrainID verification code") String subject,
        @DefaultValue("Your verification code is {code}.") String bodyTemplate) {

    private static final String CODE_PLACEHOLDER = "{code}";

    public EmailCodeProperties {
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("brainid.authentication.email.subject must not be blank");
        }
        if (bodyTemplate == null || !bodyTemplate.contains(CODE_PLACEHOLDER)) {
            throw new IllegalArgumentException(
                    "brainid.authentication.email.body-template must contain the {code} placeholder");
        }
    }

    public String renderBody(String code) {
        return bodyTemplate.replace(CODE_PLACEHOLDER, code);
    }
}