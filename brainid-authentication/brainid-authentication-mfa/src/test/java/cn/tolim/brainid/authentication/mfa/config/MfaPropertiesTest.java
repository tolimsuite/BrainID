package cn.tolim.brainid.authentication.mfa.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import cn.tolim.brainid.authentication.mfa.totp.TotpSettings;
import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnSettings;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class MfaPropertiesTest {

    private static final String RP_ID = "id.example.com";
    private static final String ORIGIN = "https://id.example.com";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class)
            .withPropertyValues(
                    "brainid.mfa.webauthn.rp-id=" + RP_ID,
                    "brainid.mfa.webauthn.origin=" + ORIGIN);

    @Test
    void bindsFactorDefaults() {
        runner.run(context -> {
            MfaProperties properties = context.getBean(MfaProperties.class);

            assertThat(properties.totp().issuer()).isEqualTo("BrainID");
            assertThat(properties.totp().window()).isEqualTo(1);
            assertThat(properties.totp().enrollmentLimit()).isEqualTo(5);
            assertThat(properties.webauthn().rpId()).isEqualTo(RP_ID);
            assertThat(properties.webauthn().rpName()).isEqualTo("BrainID");
            assertThat(properties.webauthn().origin()).isEqualTo(ORIGIN);
            assertThat(properties.webauthn().timeout()).isEqualTo(Duration.ofSeconds(60));
            assertThat(properties.webauthn().userVerificationRequired()).isTrue();
            assertThat(properties.webauthn().challengeTtl()).isEqualTo(Duration.ofMinutes(5));
        });
    }

    @Test
    void bindsOverrides() {
        runner.withPropertyValues(
                        "brainid.mfa.totp.issuer=Example",
                        "brainid.mfa.totp.window=2",
                        "brainid.mfa.totp.enrollment-limit=3",
                        "brainid.mfa.webauthn.rp-name=Example ID",
                        "brainid.mfa.webauthn.timeout=90s",
                        "brainid.mfa.webauthn.user-verification-required=false",
                        "brainid.mfa.webauthn.challenge-ttl=2m")
                .run(context -> {
                    MfaProperties properties = context.getBean(MfaProperties.class);

                    assertThat(properties.totp().issuer()).isEqualTo("Example");
                    assertThat(properties.totp().window()).isEqualTo(2);
                    assertThat(properties.totp().enrollmentLimit()).isEqualTo(3);
                    assertThat(properties.webauthn().rpName()).isEqualTo("Example ID");
                    assertThat(properties.webauthn().timeout()).isEqualTo(Duration.ofSeconds(90));
                    assertThat(properties.webauthn().userVerificationRequired()).isFalse();
                    assertThat(properties.webauthn().challengeTtl()).isEqualTo(Duration.ofMinutes(2));
                });
    }

    @Test
    void acceptsAValidWebAuthnSettings() {
        WebAuthnSettings settings = new WebAuthnSettings(
                "ID.Example.com",
                "BrainID",
                ORIGIN,
                Duration.ofSeconds(60),
                true,
                Duration.ofMinutes(5));

        assertThat(settings.rpId()).isEqualTo(RP_ID);
        assertThat(settings.timeoutMillis()).isEqualTo(60_000);
    }

    @Test
    void rejectsBlankOrMalformedRelyingPartySettings() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> settings(null, "BrainID", ORIGIN))
                .withMessageContaining("rpId");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> settings("https://id.example.com", "BrainID", ORIGIN))
                .withMessageContaining("rpId");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> settings("127.0.0.1", "BrainID", "http://127.0.0.1"))
                .withMessageContaining("rpId");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> settings(RP_ID, " ", ORIGIN))
                .withMessageContaining("rpName");
    }

    @Test
    void rejectsOriginsThatDoNotMatchTheRelyingParty() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> settings(RP_ID, "BrainID", "https://other.example.com"))
                .withMessageContaining("not part of rpId");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> settings(RP_ID, "BrainID", "http://id.example.com"))
                .withMessageContaining("https");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> settings(RP_ID, "BrainID", "https://id.example.com/path"))
                .withMessageContaining("path");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> settings(RP_ID, "BrainID", "not a url"))
                .withMessageContaining("absolute URL");
    }

    @Test
    void acceptsASubdomainOriginAndLocalhostOverHttp() {
        assertThat(settings(RP_ID, "BrainID", "https://login.id.example.com").origin())
                .isEqualTo("https://login.id.example.com");
        assertThat(settings("localhost", "BrainID", "http://localhost:8080").origin())
                .isEqualTo("http://localhost:8080");
    }

    @Test
    void rejectsNonPositiveTimeouts() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new WebAuthnSettings(
                        RP_ID, "BrainID", ORIGIN, Duration.ZERO, true, Duration.ofMinutes(5)))
                .withMessageContaining("timeout");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new WebAuthnSettings(
                        RP_ID, "BrainID", ORIGIN, Duration.ofSeconds(60), true, Duration.ZERO))
                .withMessageContaining("challengeTtl");
    }

    @Test
    void validatesTotpSettingsBoundaries() {
        assertThat(new TotpSettings(" BrainID ", 1, 5).issuer()).isEqualTo("BrainID");
        assertThat(new TotpSettings("BrainID", 0, 1).window()).isZero();
        assertThat(new TotpSettings("BrainID", 2, 20).enrollmentLimit()).isEqualTo(20);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TotpSettings(" ", 1, 5))
                .withMessageContaining("issuer");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TotpSettings("BrainID", -1, 5))
                .withMessageContaining("window");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TotpSettings("BrainID", 3, 5))
                .withMessageContaining("window");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TotpSettings("BrainID", 1, 0))
                .withMessageContaining("enrollmentLimit");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TotpSettings("BrainID", 1, 21))
                .withMessageContaining("enrollmentLimit");
    }

    private static WebAuthnSettings settings(String rpId, String rpName, String origin) {
        return new WebAuthnSettings(rpId, rpName, origin, Duration.ofSeconds(60), true, Duration.ofMinutes(5));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(MfaProperties.class)
    static class TestConfiguration {
    }
}