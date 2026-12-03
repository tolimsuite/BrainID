package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import org.springframework.security.crypto.password.PasswordEncoder;

public class LdapShaPasswordEncoder implements PasswordEncoder {

    private boolean forceLowerCasePrefix;

    public LdapShaPasswordEncoder() {
    }

    @Override
    public String encode(CharSequence rawPass) {
        throw unsupported();
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        throw unsupported();
    }

    public void setForceLowerCasePrefix(boolean forceLowerCasePrefix) {
        this.forceLowerCasePrefix = forceLowerCasePrefix;
    }

    private CryptoUnavailableException unsupported() {
        return new CryptoUnavailableException(
                "LDAP SHA/SSHA (SHA-1) passwords are prohibited; migrate to a compliant encoder"
                        + (forceLowerCasePrefix ? " (lower-case prefix requested)" : ""));
    }
}
