package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class PasswordReciprocalTest {

    @Test
    public void reciprocalValuesRoundTrip() {
        PasswordReciprocal.setReciprocalKey("5da4e05b8e67049d599ea3ed02f095a8d");
        String password = "x8zPbCya";
        String encoded = PasswordReciprocal.getInstance().encode(password);
        assertEquals(password, PasswordReciprocal.getInstance().decoder(encoded));
        assertTrue(PasswordReciprocal.getInstance().matches(password, encoded));
    }

    @Test
    public void legacyValuesFailClosed() {
        String legacyV1 = "$2a$10$Q/lGCwsetv/J7/LEFBmpxu6ba953da1c35a53559a85073a"
                + "183e1c3f34e52af6134a54452b606d84593870a";
        String legacyV2 = "$2b$10$i0iY3dS7G7122ba7e53a3825e9c4b5965de9a092348482627c5f086ef";
        assertThrows(CryptoUnavailableException.class,
                () -> PasswordReciprocal.getInstance().decoder(legacyV1));
        assertThrows(CryptoUnavailableException.class,
                () -> PasswordReciprocal.getInstance().decoder(legacyV2));
        assertFalse(PasswordReciprocal.getInstance().matches("password", legacyV1));
    }

    @Test
    public void blankConfiguredKeyFailsFast() {
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> PasswordReciprocal.requireConfiguredKey(""));
        assertTrue(exception.getMessage().contains("BRAINID_RECIPROCAL"));
    }
}
