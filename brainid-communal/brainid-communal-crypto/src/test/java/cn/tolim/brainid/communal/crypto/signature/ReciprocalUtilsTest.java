package cn.tolim.brainid.communal.crypto.signature;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ReciprocalUtilsTest {

    @Test
    public void passwordReciprocalRoundTrips() {
        PasswordReciprocal.setReciprocalKey("0123456789abcdef0123456789abcdef");
        String value = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
        String encoded = PasswordReciprocal.getInstance().encode(value);
        assertEquals(value, PasswordReciprocal.getInstance().decoder(encoded));
        assertEquals(true, PasswordReciprocal.getInstance().matches(value, encoded));
    }

    @Test
    public void aesReciprocalRoundTripsAndDesFailsClosed() {
        String cipher = ReciprocalUtils.aesEncode("payload", "0123456789abcdef");
        assertEquals("payload", ReciprocalUtils.aesDecoder(cipher, "0123456789abcdef"));
        assertThrows(CryptoUnavailableException.class,
                () -> ReciprocalUtils.encode("payload", "01234567", ReciprocalUtils.Algorithm.DES));
    }

    @Test
    public void reciprocalUtilsV1IsReadOnlyAndFailsClosed() {
        assertThrows(CryptoUnavailableException.class,
                () -> ReciprocalUtilsV1.aesDecoder("cipher", "0123456789abcdef"));
    }
}
