package cn.tolim.brainid.sso.directory;

import cn.tolim.brainid.communal.crypto.cert.CryptoException;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreType;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreUtil;
import org.apache.commons.lang3.StringUtils;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.File;
import java.io.FileNotFoundException;
import java.security.GeneralSecurityException;
import java.util.Locale;

final class DirectoryTlsContext {

    private DirectoryTlsContext() {
    }

    static SSLContext create(DirectoryTlsProperties properties) {
        if (properties.port() < 1 || properties.port() > 65535) {
            throw new IllegalStateException(
                    "brainid.directory.tls.port must be a TCP port; got " + properties.port());
        }
        if (StringUtils.isBlank(properties.keystore())) {
            throw new IllegalStateException(
                    "brainid.directory.tls.keystore is required when TLS is enabled");
        }
        if (StringUtils.isBlank(properties.keystorePassword())) {
            throw new IllegalStateException(
                    "brainid.directory.tls.keystore-password is required when TLS is enabled");
        }
        char[] password = properties.keystorePassword().toCharArray();
        try {
            var keyStore = KeyStoreUtil.loadKeyStore(new File(properties.keystore()), password,
                    keyStoreType(properties.keystoreType()));
            KeyManagerFactory keyManagerFactory = KeyManagerFactory.getInstance(
                    KeyManagerFactory.getDefaultAlgorithm());
            keyManagerFactory.init(keyStore, password);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(keyManagerFactory.getKeyManagers(), null, null);
            return context;
        } catch (FileNotFoundException exception) {
            throw new IllegalStateException(
                    "brainid.directory.tls.keystore does not exist: " + properties.keystore(),
                    exception);
        } catch (CryptoException | GeneralSecurityException exception) {
            throw new IllegalStateException(
                    "The directory TLS keystore " + properties.keystore() + " cannot be used",
                    exception);
        }
    }

    private static KeyStoreType keyStoreType(String configured) {
        try {
            return KeyStoreType.valueOf(configured.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "brainid.directory.tls.keystore-type must be JKS or PKCS12; got " + configured,
                    exception);
        }
    }
}