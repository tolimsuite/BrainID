package cn.tolim.brainid.communal.crypto.keystore;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class KeyStoreUtilTest {

    private static final String PASSWORD = "test-keystore-password";
    private static final String ALIAS = "test-idp";

    @Test
    void clonesAndEncodesTrustStoreWithAdditionalCertificate() {
        KeyStoreLoader loader = loader();
        loader.afterPropertiesSet();
        byte[] source = loader.withKeyStore(store -> KeyStoreUtil.keyStore2Bytes(store, PASSWORD));
        byte[] certificate = loader.withKeyStore(
                store -> store.getCertificate(ALIAS).getEncoded());

        byte[] encoded = KeyStoreUtil.addTrustCertificateAndEncode(
                KeyStoreUtil.bytes2KeyStore(source, "JKS", PASSWORD),
                "JKS", PASSWORD, certificate, "trusted-sp");

        boolean containsAlias = KeyStoreUtil.withKeyStore(
                encoded, "JKS", PASSWORD, store -> store.containsAlias("trusted-sp"));
        assertThat(containsAlias).isTrue();
    }

    @Test
    void exposesLoadedKeyStoreThroughCallback() {
        KeyStoreLoader loader = loader();
        loader.afterPropertiesSet();

        boolean loaded = loader.withKeyStore(store -> store.containsAlias(ALIAS));

        assertThat(loaded).isTrue();
    }

    @Test
    void encodesAndDecodesBase64KeyStore() throws Exception {
        KeyStoreLoader loader = loader();
        loader.afterPropertiesSet();
        String encoded = loader.withKeyStore(
                store -> KeyStoreUtil.keyStore2Base64(store, PASSWORD));

        boolean containsAlias = KeyStoreUtil.base642KeyStore(encoded, PASSWORD)
                .containsAlias(ALIAS);

        assertThat(containsAlias).isTrue();
    }

    @Test
    void savesAndLoadsKeyStoreFile(@TempDir Path directory) throws Exception {
        KeyStoreLoader loader = loader();
        loader.afterPropertiesSet();
        Path target = directory.resolve("saved.jks");

        loader.withKeyStore(store -> KeyStoreUtil.saveKeyStore(
                store, target.toFile(), PASSWORD.toCharArray()));
        boolean containsAlias = KeyStoreUtil.loadKeyStore(
                target.toFile(), PASSWORD.toCharArray(), KeyStoreType.JKS).containsAlias(ALIAS);

        assertThat(containsAlias).isTrue();
    }

    private KeyStoreLoader loader() {
        KeyStoreLoader loader = new KeyStoreLoader();
        loader.setKeystoreFile(new org.springframework.core.io.ClassPathResource("keystore/test-idp.jks"));
        loader.setKeystorePassword(PASSWORD);
        loader.setKeystoreType("JKS");
        loader.setAlias(ALIAS);
        return loader;
    }
}
