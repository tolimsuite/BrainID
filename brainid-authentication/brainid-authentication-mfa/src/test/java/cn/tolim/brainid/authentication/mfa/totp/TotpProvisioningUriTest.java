package cn.tolim.brainid.authentication.mfa.totp;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.communal.crypto.totp.TotpEnrollment;
import org.junit.jupiter.api.Test;

class TotpProvisioningUriTest {

    private static final TotpEnrollment ENROLLMENT =
            new TotpEnrollment("totp-key", "JBSWY3DPEHPK3PXP", "SHA256", 6, 30);

    @Test
    void buildsTheStandardTotpKeyUri() {
        String uri = TotpProvisioningUri.create("BrainID", "alice@example.com", ENROLLMENT);

        assertThat(uri).isEqualTo("otpauth://totp/BrainID:alice@example.com"
                + "?secret=JBSWY3DPEHPK3PXP&issuer=BrainID&algorithm=SHA256&digits=6&period=30");
    }

    @Test
    void percentEncodesIssuerAndAccountInLabelAndIssuerParameter() {
        String uri = TotpProvisioningUri.create("Brain ID", "a b+c:d/e", ENROLLMENT);

        assertThat(uri).startsWith("otpauth://totp/Brain%20ID:a%20b%2Bc%3Ad%2Fe?");
        assertThat(uri).contains("&issuer=Brain%20ID&");
    }

    @Test
    void encodesNonAsciiTextAsUtf8() {
        String uri = TotpProvisioningUri.create("Ångström", "Jörg", ENROLLMENT);

        assertThat(uri).startsWith("otpauth://totp/%C3%85ngstr%C3%B6m:J%C3%B6rg?");
    }

    @Test
    void carriesTheEnrollmentAlgorithmDigitsAndPeriod() {
        TotpEnrollment custom = new TotpEnrollment("totp-key", "MZXW6YTBOI", "SHA256", 6, 30);

        String uri = TotpProvisioningUri.create("BrainID", "alice", custom);

        assertThat(uri).contains("algorithm=SHA256", "digits=6", "period=30");
    }
}