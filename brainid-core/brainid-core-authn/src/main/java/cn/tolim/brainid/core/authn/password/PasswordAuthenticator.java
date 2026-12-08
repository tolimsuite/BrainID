package cn.tolim.brainid.core.authn.password;

import java.util.Objects;

import cn.tolim.brainid.communal.crypto.password.PasswordHasher;

public final class PasswordAuthenticator {

    private final PasswordHasher passwordHasher;

    public PasswordAuthenticator(PasswordHasher passwordHasher) {
        this.passwordHasher = passwordHasher;
    }

    public PasswordVerification verify(String password, String encodedPassword) {
        Objects.requireNonNull(password, "password must not be null");
        if (encodedPassword == null || encodedPassword.isBlank()) {
            throw new IllegalArgumentException("encodedPassword must not be blank");
        }
        boolean matched = passwordHasher.matches(password, encodedPassword);
        return new PasswordVerification(matched, matched && passwordHasher.needsRehash(encodedPassword));
    }
}