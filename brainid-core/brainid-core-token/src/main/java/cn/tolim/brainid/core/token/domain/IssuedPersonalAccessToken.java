package cn.tolim.brainid.core.token.domain;

import java.util.Objects;

public record IssuedPersonalAccessToken(String rawToken, PersonalAccessToken token) {

    public IssuedPersonalAccessToken {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("rawToken must not be blank");
        }
        Objects.requireNonNull(token, "token must not be null");
    }

    // the raw token is handed back once and must never reach logs
    @Override
    public String toString() {
        return "IssuedPersonalAccessToken[token=" + token + "]";
    }
}