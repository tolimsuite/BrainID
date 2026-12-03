package cn.tolim.brainid.communal.crypto.password;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Pbkdf2PasswordEncoderTest {

    private final Pbkdf2PasswordEncoder encoder = new Pbkdf2PasswordEncoder();

    @Test
    void encodeAndMatchRoundTrip() {
        String encoded = encoder.encode("correct horse battery staple");

        assertTrue(encoded.startsWith("$pbkdf2$"));
        assertTrue(encoder.matches("correct horse battery staple", encoded));
        assertFalse(encoder.matches("wrong password", encoded));
    }

    @Test
    void everyEncodingUsesAFreshSalt() {
        String first = encoder.encode("same password");
        String second = encoder.encode("same password");

        assertNotEquals(first, second);
        assertTrue(encoder.matches("same password", first));
        assertTrue(encoder.matches("same password", second));
    }

    @Test
    void tamperedValueIsRejected() {
        String encoded = encoder.encode("password");
        String tampered = encoded.substring(0, encoded.length() - 2) + "AA";

        assertFalse(encoder.matches("password", tampered));
    }
}
