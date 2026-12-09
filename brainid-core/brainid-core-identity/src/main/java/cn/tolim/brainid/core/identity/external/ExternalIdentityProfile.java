package cn.tolim.brainid.core.identity.external;

import java.util.Locale;
import java.util.Objects;

import cn.tolim.brainid.communal.core.text.Texts;

public record ExternalIdentityProfile(
        ExternalIdentity identity,
        String displayName,
        String email,
        String phone) {

    public ExternalIdentityProfile {
        Objects.requireNonNull(identity, "identity must not be null");
        displayName = Texts.blankToNull(displayName);
        email = normalizeEmail(email);
        phone = Texts.blankToNull(phone);
    }

    private static String normalizeEmail(String value) {
        String normalized = Texts.blankToNull(value);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }
}