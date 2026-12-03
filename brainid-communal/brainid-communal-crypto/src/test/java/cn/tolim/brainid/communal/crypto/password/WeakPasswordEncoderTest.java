package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeakPasswordEncoderTest {

    @Test
    void md4IsRejected() {
        assertThrows(CryptoUnavailableException.class,
                () -> new Md4PasswordEncoder().encode("password"));
        assertThrows(CryptoUnavailableException.class,
                () -> new Md4PasswordEncoder().matches("password", "encoded"));
    }

    @Test
    void ldapShaIsRejected() {
        assertThrows(CryptoUnavailableException.class,
                () -> new LdapShaPasswordEncoder().encode("password"));
        assertThrows(CryptoUnavailableException.class,
                () -> new LdapShaPasswordEncoder().matches("password", "encoded"));
    }

    @Test
    void md5AndSha1MessageDigestEncodersAreRejected() {
        assertThrows(CryptoUnavailableException.class,
                () -> new MessageDigestPasswordEncoder("MD5"));
        assertThrows(CryptoUnavailableException.class,
                () -> new MessageDigestPasswordEncoder("SHA-1"));
    }

    @Test
    void sha256MessageDigestEncoderStillWorks() {
        MessageDigestPasswordEncoder encoder = new MessageDigestPasswordEncoder("SHA-256");

        String encoded = encoder.encode("password");

        assertTrue(encoder.matches("password", encoded));
        assertFalse(encoder.matches("wrong", encoded));
    }
}
