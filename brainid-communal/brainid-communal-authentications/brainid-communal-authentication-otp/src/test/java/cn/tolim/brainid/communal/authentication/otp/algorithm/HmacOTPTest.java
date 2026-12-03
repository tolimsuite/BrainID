package cn.tolim.brainid.communal.authentication.otp.algorithm;

import cn.tolim.brainid.communal.crypto.codec.Base32Utils;
import org.junit.jupiter.api.Test;

import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;

import static org.assertj.core.api.Assertions.assertThat;

class HmacOTPTest {

    private static final String SEED = "DCGAGPE2BCDBD6D3FG4NX2QGACVIHXP4";

    @Test
    void generatesSixDigitCodeFromCounter() {
        assertThat(HmacOTP.gen(Base32Utils.decode(SEED), 3, 6)).isEqualTo("954237");
    }

    @Test
    void hotpGeneratesSameCodeWithoutChecksum() throws InvalidKeyException, NoSuchAlgorithmException {
        assertThat(HOTP.generateOTP(Base32Utils.decode(SEED), 3, 6, false, -1)).isEqualTo("954237");
    }
}
