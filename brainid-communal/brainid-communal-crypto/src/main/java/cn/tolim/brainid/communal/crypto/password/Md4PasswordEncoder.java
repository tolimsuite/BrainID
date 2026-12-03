package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import org.springframework.security.crypto.password.PasswordEncoder;

public class Md4PasswordEncoder implements PasswordEncoder {

    private boolean encodeHashAsBase64;

    public void setEncodeHashAsBase64(boolean encodeHashAsBase64) {
        this.encodeHashAsBase64 = encodeHashAsBase64;
    }

    @Override
    public String encode(CharSequence rawPassword) {
        throw unsupported();
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        throw unsupported();
    }

    private CryptoUnavailableException unsupported() {
        return new CryptoUnavailableException(
                "MD4 passwords are not supported; migrate to a compliant encoder"
                        + (encodeHashAsBase64 ? " (Base64 mode requested)" : ""));
    }
}
