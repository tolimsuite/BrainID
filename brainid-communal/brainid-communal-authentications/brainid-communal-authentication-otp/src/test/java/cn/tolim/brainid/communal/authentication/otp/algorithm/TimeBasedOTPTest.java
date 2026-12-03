package cn.tolim.brainid.communal.authentication.otp.algorithm;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TimeBasedOTPTest {

    private static final String KEY = "a1270caecf007f2303cc9db12597a9694ff541aa";

    @Test
    void generatesHmacSha1CodeForCounter() {
        assertThat(TimeBasedOTP.genOTP(KEY, "1", "6")).isEqualTo("134169");
    }

    @Test
    void generatesHmacSha256CodeForPaddedCounter() {
        assertThat(TimeBasedOTP.genOTPHmacSHA256(KEY, "0000000000000001", "6")).isEqualTo("318632");
    }

    @Test
    void generatesHmacSha512CodeForPaddedCounter() {
        assertThat(TimeBasedOTP.genOTPHmacSHA512(KEY, "0000000000000001", "6")).isEqualTo("980256");
    }
}
