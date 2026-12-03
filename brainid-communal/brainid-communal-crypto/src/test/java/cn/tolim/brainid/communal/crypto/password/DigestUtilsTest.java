package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class DigestUtilsTest {

    @Test
    public void sha256HexProducesKnownDigest() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                DigestUtils.sha256Hex("abc"));
    }

    @Test
    public void prohibitedDigestsFailClosed() {
        assertThrows(CryptoUnavailableException.class, () -> DigestUtils.md5Hex("abc"));
        assertThrows(CryptoUnavailableException.class, () -> DigestUtils.sha1Hex("abc"));
        assertThrows(CryptoUnavailableException.class, () -> DigestUtils.md5B64("abc"));
        assertThrows(CryptoUnavailableException.class, () -> DigestUtils.sha1B64("abc"));
    }
}
