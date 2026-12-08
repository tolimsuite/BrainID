package cn.tolim.brainid.communal.crypto.totp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TotpTest {

    private static final byte[] RFC_6238_SHA256_SEED =
            "12345678901234567890123456789012".getBytes(StandardCharsets.US_ASCII);

    private CryptoFacade facade;

    @BeforeEach
    void setUp() {
        facade = CryptoFacade.create();
    }

    @AfterEach
    void tearDown() {
        facade.close();
    }

    @Test
    void matchesRfc6238Sha256Vectors() {
        TotpEnrollment enrollment = facade.totp().importSecret(RFC_6238_SHA256_SEED);

        // RFC 6238 publishes eight digits; this service uses the standard six-digit truncation.
        assertThat(facade.totp().generate(enrollment.keyId(), Instant.ofEpochSecond(59)))
                .isEqualTo("119246");
        assertThat(facade.totp().generate(enrollment.keyId(), Instant.ofEpochSecond(1_111_111_109)))
                .isEqualTo("084774");
        assertThat(facade.totp().generate(enrollment.keyId(), Instant.ofEpochSecond(1_111_111_111)))
                .isEqualTo("062674");
        assertThat(facade.totp().generate(enrollment.keyId(), Instant.ofEpochSecond(1_234_567_890)))
                .isEqualTo("819424");
        assertThat(facade.totp().generate(enrollment.keyId(), Instant.ofEpochSecond(2_000_000_000)))
                .isEqualTo("698825");
        assertThat(facade.totp().generate(enrollment.keyId(), Instant.ofEpochSecond(20_000_000_000L)))
                .isEqualTo("737706");
    }

    @Test
    void verifiesCurrentAndAdjacentWindows() {
        TotpEnrollment enrollment = facade.totp().importSecret(RFC_6238_SHA256_SEED);
        String code = facade.totp().generate(enrollment.keyId(), Instant.ofEpochSecond(59));

        assertThat(facade.totp().verify(enrollment.keyId(), code, Instant.ofEpochSecond(59), 0)).isTrue();
        assertThat(facade.totp().verify(enrollment.keyId(), code, Instant.ofEpochSecond(89), 1)).isTrue();
        assertThat(facade.totp().verify(enrollment.keyId(), code, Instant.ofEpochSecond(119), 1)).isFalse();
        assertThat(facade.totp().verify(enrollment.keyId(), "000000", Instant.ofEpochSecond(59), 1)).isFalse();
    }

    @Test
    void rejectsMalformedCodesAndOutOfRangeWindow() {
        TotpEnrollment enrollment = facade.totp().importSecret(RFC_6238_SHA256_SEED);
        Instant now = Instant.ofEpochSecond(59);

        assertThat(facade.totp().verify(enrollment.keyId(), null, now, 1)).isFalse();
        assertThat(facade.totp().verify(enrollment.keyId(), "12345", now, 1)).isFalse();
        assertThat(facade.totp().verify(enrollment.keyId(), "12345a", now, 1)).isFalse();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.totp().verify(enrollment.keyId(), "123456", now, -1))
                .withMessageContaining("window");
    }

    @Test
    void createsEnrollmentWithoutLeakingSecretInToString() {
        TotpEnrollment enrollment = facade.totp().createEnrollment();

        assertThat(enrollment.secretBase32()).matches("[A-Z2-7]+");
        assertThat(enrollment.algorithm()).isEqualTo("SHA256");
        assertThat(enrollment.digits()).isEqualTo(6);
        assertThat(enrollment.periodSeconds()).isEqualTo(30);
        assertThat(enrollment.toString()).doesNotContain(enrollment.secretBase32());
        assertThat(facade.totp().verify(
                        enrollment.keyId(),
                        facade.totp().generate(enrollment.keyId(), Instant.ofEpochSecond(59)),
                        Instant.ofEpochSecond(59),
                        0))
                .isTrue();
    }

    @Test
    void rejectsShortSecrets() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.totp().importSecret(new byte[8]))
                .withMessageContaining("between");
    }

    @Test
    void destroysKey() {
        TotpEnrollment enrollment = facade.totp().importSecret(RFC_6238_SHA256_SEED);
        facade.totp().destroyKey(enrollment.keyId());

        assertThatThrownBy(() -> facade.totp().generate(enrollment.keyId(), Instant.ofEpochSecond(59)))
                .isInstanceOf(RuntimeException.class);
    }
}