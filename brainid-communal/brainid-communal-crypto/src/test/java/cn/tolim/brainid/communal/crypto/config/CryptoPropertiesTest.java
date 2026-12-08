package cn.tolim.brainid.communal.crypto.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class CryptoPropertiesTest {

    @Test
    void mapsFileProviderSettings() {
        CryptoProperties properties = new CryptoProperties(
                "file", "/var/lib/brainid/keys", "master-password", null, null);

        assertThat(properties.toSettings())
                .containsEntry("spissatus.key.provider", "file")
                .containsEntry("spissatus.key.file.directory", "/var/lib/brainid/keys")
                .containsEntry("spissatus.key.master.password", "master-password");
    }

    @Test
    void mapsKeystoreProviderSettings() {
        CryptoProperties properties = new CryptoProperties(
                "keystore", null, null, "/var/lib/brainid/keys.jceks", "store-password");

        assertThat(properties.toSettings())
                .containsEntry("spissatus.key.provider", "keystore")
                .containsEntry("spissatus.key.keystore.path", "/var/lib/brainid/keys.jceks")
                .containsEntry("spissatus.key.keystore.password", "store-password");
    }

    @Test
    void requiresFileSettings() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CryptoProperties("file", null, "password", null, null))
                .withMessageContaining("keyFileDirectory");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CryptoProperties("file", "/keys", null, null, null))
                .withMessageContaining("masterPassword");
    }

    @Test
    void requiresKeystoreSettings() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CryptoProperties("keystore", null, null, null, "password"))
                .withMessageContaining("keyStorePath");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CryptoProperties("keystore", null, null, "/keys", null))
                .withMessageContaining("keyStorePassword");
    }

    @Test
    void allowsExplicitMemoryProvider() {
        CryptoProperties properties = new CryptoProperties("memory", null, null, null, null);

        assertThat(properties.toSettings()).containsEntry("spissatus.key.provider", "memory");
    }

    @Test
    void rejectsUnknownProvider() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CryptoProperties("vault", null, null, null, null))
                .withMessageContaining("keyProvider");
    }

    @Test
    void doesNotExposeSecretsInToString() {
        CryptoProperties properties = new CryptoProperties(
                "file", "/keys", "master-password", null, null);

        assertThat(properties.toString())
                .doesNotContain("master-password")
                .contains("file");
    }
}