package cn.tolim.brainid.communal.crypto.keystore;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KeyStoreLoaderTest {

    private static final String PASSWORD = "test-keystore-password";
    private static final String ALIAS = "test-idp";

    @Test
    void loadsJksAndExposesOpaqueKeyStore() {
        KeyStoreLoader loader = loader("keystore/test-idp.jks", "JKS", ALIAS);

        loader.afterPropertiesSet();

        assertThat(loader.isLoaded()).isTrue();
        assertThat(loader.getAlias()).isEqualTo(ALIAS);
        boolean containsAlias = loader.withKeyStore(store -> store.containsAlias(ALIAS));
        assertThat(containsAlias).isTrue();
    }

    @Test
    void loadsPkcs12() {
        KeyStoreLoader loader = loader("keystore/test-idp.p12", "PKCS12", ALIAS);

        loader.afterPropertiesSet();

        boolean containsAlias = loader.withKeyStore(store -> store.containsAlias(ALIAS));
        assertThat(containsAlias).isTrue();
    }

    @Test
    void failsWithClearMessageForWrongPassword() {
        KeyStoreLoader loader = loader("keystore/test-idp.jks", "JKS", ALIAS);
        loader.setKeystorePassword("wrong-password");

        assertThatThrownBy(loader::afterPropertiesSet)
                .isInstanceOf(KeyStoreLoadException.class)
                .hasMessageContaining("path=")
                .hasMessageContaining("type=JKS")
                .hasMessageContaining("alias=" + ALIAS)
                .hasMessageNotContaining("wrong-password");
    }

    @Test
    void failsForMissingFile() {
        KeyStoreLoader loader = new KeyStoreLoader();
        loader.setKeystoreFile(new FileSystemResource("keystore/missing-idp.jks"));
        loader.setKeystorePassword(PASSWORD);
        loader.setAlias(ALIAS);

        assertThatThrownBy(loader::afterPropertiesSet)
                .isInstanceOf(KeyStoreLoadException.class)
                .hasMessageContaining("missing-idp.jks")
                .hasMessageContaining("type=JKS")
                .hasMessageContaining("alias=" + ALIAS);
    }

    @Test
    void failsForMissingAlias() {
        KeyStoreLoader loader = loader("keystore/test-idp.jks", "JKS", "missing-alias");

        assertThatThrownBy(loader::afterPropertiesSet)
                .isInstanceOf(KeyStoreLoadException.class)
                .hasMessageContaining("alias=missing-alias");
    }

    @Test
    void failsForBlankPassword() {
        KeyStoreLoader loader = loader("keystore/test-idp.jks", "JKS", ALIAS);
        loader.setKeystorePassword(" ");

        assertThatThrownBy(loader::afterPropertiesSet)
                .isInstanceOf(KeyStoreLoadException.class)
                .hasMessageContaining("password is blank");
    }

    private KeyStoreLoader loader(String resource, String type, String alias) {
        KeyStoreLoader loader = new KeyStoreLoader();
        loader.setKeystoreFile(new ClassPathResource(resource));
        loader.setKeystorePassword(PASSWORD);
        loader.setKeystoreType(type);
        loader.setAlias(alias);
        return loader;
    }
}
