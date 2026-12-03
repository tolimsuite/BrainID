package cn.tolim.brainid.communal.authentication.otp.algorithm;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OtpKeyUriFormatTest {

    private static final String SECRET = "GIWVWOL7EI5WLVZPDMROEPSTFBEVO77Q";

    @Test
    void formatsTotpUriWithIssuerAndPeriod() {
        OtpKeyUriFormat format = new OtpKeyUriFormat(OtpKeyUriFormat.Types.TOTP, SECRET, "connsec.com");
        format.setPeriod(60);

        assertThat(format.format("shiming")).isEqualTo(
                "otpauth://totp/shiming?secret=" + SECRET + "&issuer=connsec.com&period=60");
    }

    @Test
    void formatsHotpUriWithCounter() {
        OtpKeyUriFormat format = new OtpKeyUriFormat(OtpKeyUriFormat.Types.HOTP, SECRET);
        format.setCounter(5L);

        assertThat(format.format("shiming")).isEqualTo(
                "otpauth://hotp/shiming?secret=" + SECRET + "&counter=5");
    }
}
