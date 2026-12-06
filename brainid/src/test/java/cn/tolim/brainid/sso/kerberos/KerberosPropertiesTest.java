package cn.tolim.brainid.sso.kerberos;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KerberosPropertiesTest {

    private static final String SERVICE_PRINCIPAL = "HTTP/sso.example.test@EXAMPLE.TEST";

    @TempDir
    Path tempDir;

    @Test
    void requiresAServicePrincipalWhenEnabled() {
        assertThatThrownBy(() -> new KerberosProperties(true, " ", keytab(), false,
                List.of(), "", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("brainid.kerberos.service-principal");
    }

    @Test
    void requiresAKeytabWhenEnabled() {
        assertThatThrownBy(() -> new KerberosProperties(true, SERVICE_PRINCIPAL, " ", false,
                List.of(), "", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("brainid.kerberos.keytab");
    }

    @Test
    void requiresAnExistingKeytabWhenEnabled() {
        String missing = tempDir.resolve("missing.keytab").toString();

        assertThatThrownBy(() -> new KerberosProperties(true, SERVICE_PRINCIPAL, missing, false,
                List.of(), "", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("brainid.kerberos.keytab");
    }

    @Test
    void acceptsAReadableKeytabWhenEnabled() {
        KerberosProperties properties = new KerberosProperties(true, SERVICE_PRINCIPAL, keytab(),
                false, List.of("EXAMPLE.TEST"), "tenant-1", true);

        assertThat(properties.enabled()).isTrue();
        assertThat(properties.servicePrincipal()).isEqualTo(SERVICE_PRINCIPAL);
        assertThat(properties.allowedRealms()).containsExactly("EXAMPLE.TEST");
        assertThat(properties.challenge()).isTrue();
    }

    @Test
    void toleratesMissingKeyMaterialWhileDisabled() {
        KerberosProperties properties =
                new KerberosProperties(false, null, null, false, null, null, false);

        assertThat(properties.servicePrincipal()).isEmpty();
        assertThat(properties.keytab()).isEmpty();
        assertThat(properties.allowedRealms()).isEmpty();
        assertThat(properties.defaultInstId()).isEmpty();
    }

    @Test
    void allowsAnyRealmWhenNoRestrictionIsConfigured() {
        KerberosProperties properties =
                new KerberosProperties(false, "", "", false, List.of(), "", false);

        assertThat(properties.allowsRealm("ANY.TEST")).isTrue();
    }

    @Test
    void matchesAllowedRealmsIgnoringCase() {
        KerberosProperties properties = new KerberosProperties(false, "", "", false,
                List.of("example.test"), "", false);

        assertThat(properties.allowsRealm("EXAMPLE.TEST")).isTrue();
        assertThat(properties.allowsRealm("OTHER.TEST")).isFalse();
    }

    private String keytab() {
        try {
            return Files.createFile(tempDir.resolve("brainid.keytab")).toString();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}