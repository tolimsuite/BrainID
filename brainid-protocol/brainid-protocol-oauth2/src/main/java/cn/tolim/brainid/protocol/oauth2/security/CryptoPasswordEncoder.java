package cn.tolim.brainid.protocol.oauth2.security;

import cn.tolim.brainid.communal.crypto.password.PasswordHasher;
import org.springframework.security.crypto.password.PasswordEncoder;

public final class CryptoPasswordEncoder implements PasswordEncoder {

    private final PasswordHasher passwordHasher;

    public CryptoPasswordEncoder(PasswordHasher passwordHasher) {
        this.passwordHasher = passwordHasher;
    }

    @Override
    public String encode(CharSequence rawPassword) {
        return passwordHasher.hash(rawPassword.toString());
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        return passwordHasher.matches(rawPassword.toString(), encodedPassword);
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        return passwordHasher.needsRehash(encodedPassword);
    }
}