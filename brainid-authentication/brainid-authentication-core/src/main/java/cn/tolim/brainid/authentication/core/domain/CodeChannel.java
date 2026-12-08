package cn.tolim.brainid.authentication.core.domain;

import java.util.Locale;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;

public enum CodeChannel {

    EMAIL("email", AuthenticationMethod.EMAIL_CODE),
    SMS("sms", AuthenticationMethod.SMS_CODE);

    private final String provider;
    private final AuthenticationMethod method;

    CodeChannel(String provider, AuthenticationMethod method) {
        this.provider = provider;
        this.method = method;
    }

    public String provider() {
        return provider;
    }

    public AuthenticationMethod method() {
        return method;
    }

    public String normalizeSubject(String subject) {
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("subject must not be blank");
        }
        String normalized = subject.strip();
        return this == EMAIL ? normalized.toLowerCase(Locale.ROOT) : normalized;
    }

    public ExternalIdentity externalIdentity(String normalizedSubject) {
        return new ExternalIdentity(provider, normalizedSubject);
    }
}