package cn.tolim.brainid.communal.crypto.signature;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

public final class DsaSignerTest {

    private final DsaSigner signer = new DsaSigner();

    @Test
    void allDsaOperationsFailClosed() {
        assertThatThrownBy(() -> signer.sign(new byte[]{1}, new byte[]{2}))
                .isInstanceOf(CryptoUnavailableException.class);
        assertThatThrownBy(() -> signer.signB64("data", "private-key"))
                .isInstanceOf(CryptoUnavailableException.class);
        assertThatThrownBy(() -> signer.verify(new byte[]{1}, new byte[]{2}, new byte[]{3}))
                .isInstanceOf(CryptoUnavailableException.class);
        assertThatThrownBy(() -> signer.verifyB64("data", "public-key", "sign"))
                .isInstanceOf(CryptoUnavailableException.class);
    }
}
