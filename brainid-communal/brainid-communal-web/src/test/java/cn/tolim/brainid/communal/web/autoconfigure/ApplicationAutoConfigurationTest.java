package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationAutoConfigurationTest {

    private final ApplicationAutoConfiguration configuration = new ApplicationAutoConfiguration();

    @Test
    void pbkdf2EncoderMatchesAndRejectsWrongPassword() {
        PasswordEncoder encoder = configuration.passwordEncoder("pbkdf2");

        String encoded = encoder.encode("correct password");

        assertTrue(encoded.startsWith("{pbkdf2}"));
        assertTrue(encoder.matches("correct password", encoded));
        assertFalse(encoder.matches("incorrect password", encoded));
    }

    @Test
    void removedWeakEncodersAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> configuration.passwordEncoder("bcrypt"));
        assertThrows(IllegalArgumentException.class,
                () -> configuration.passwordEncoder("md5"));
        assertThrows(IllegalArgumentException.class,
                () -> configuration.passwordEncoder("sha1"));
        assertThrows(IllegalArgumentException.class,
                () -> configuration.passwordEncoder("plain"));
    }

    @Test
    void retainedSpissatusEncodersRoundTrip() {
        for (String id : new String[]{"sm3", "sha256", "sha384", "sha512"}) {
            PasswordEncoder encoder = configuration.passwordEncoder(id);
            String encoded = encoder.encode("correct password");

            assertTrue(encoded.startsWith("{" + id + "}"));
            assertTrue(encoder.matches("correct password", encoded));
            assertFalse(encoder.matches("incorrect password", encoded));
        }
    }

    @Test
    void missingReciprocalKeyFailsFast() {
        AuthJwkConfig config = new AuthJwkConfig();
        config.setSecret("test-jwt-secret-that-is-at-least-32-characters");
        config.setRefreshSecret("test-refresh-secret-at-least-32-characters");
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> configuration.passwordReciprocal(config, ""));
        assertTrue(exception.getMessage().contains("BRAINID_RECIPROCAL"));
    }
}
