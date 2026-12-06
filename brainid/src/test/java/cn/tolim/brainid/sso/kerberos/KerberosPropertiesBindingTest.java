package cn.tolim.brainid.sso.kerberos;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class KerberosPropertiesBindingTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class);

    @TempDir
    Path tempDir;

    @Test
    void bindsDisabledDefaults() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            KerberosProperties properties = context.getBean(KerberosProperties.class);
            assertThat(properties.enabled()).isFalse();
            assertThat(properties.servicePrincipal()).isEmpty();
            assertThat(properties.keytab()).isEmpty();
            assertThat(properties.allowedRealms()).isEmpty();
            assertThat(properties.defaultInstId()).isEmpty();
            assertThat(properties.challenge()).isFalse();
        });
    }

    @Test
    void bindsCommaSeparatedRealmsAndChallenge() {
        runner.withPropertyValues(
                        "brainid.kerberos.allowed-realms=EXAMPLE.TEST, OTHER.TEST",
                        "brainid.kerberos.challenge=true")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    KerberosProperties properties = context.getBean(KerberosProperties.class);
                    assertThat(properties.allowedRealms())
                            .containsExactly("EXAMPLE.TEST", "OTHER.TEST");
                    assertThat(properties.challenge()).isTrue();
                });
    }

    @Test
    void failsToStartWhenEnabledWithoutAKeytab() {
        runner.withPropertyValues(
                        "brainid.kerberos.enabled=true",
                        "brainid.kerberos.service-principal=HTTP/sso.example.test@EXAMPLE.TEST",
                        "brainid.kerberos.keytab=" + tempDir.resolve("missing.keytab"))
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .hasMessageContaining("brainid.kerberos.keytab");
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(KerberosProperties.class)
    static class PropertiesConfiguration {
    }
}