package cn.tolim.brainid.communal.crypto.keystore;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.X509Certificate;

public class KeyStoreLoader implements InitializingBean {

    private static final Logger LOGGER = LoggerFactory.getLogger(KeyStoreLoader.class);

    private KeyStore keyStore;
    private String entityName;
    private Resource keystoreFile;
    private String keystorePassword;
    private String keystoreType = "JKS";
    private String alias = "brainid";

    public KeyStoreLoader() {
    }

    @Override
    public void afterPropertiesSet() {
        validateConfiguration();
        try (InputStream input = keystoreFile.getInputStream()) {
            KeyStore loaded = KeyStore.getInstance(keystoreType);
            loaded.load(input, keystorePassword.toCharArray());
            if (!loaded.containsAlias(alias)) {
                throw failure("alias is missing");
            }
            if (!loaded.isKeyEntry(alias)) {
                throw failure("alias is not a private-key entry");
            }
            if (loaded.getCertificate(alias) == null) {
                throw failure("alias has no certificate");
            }
            keyStore = loaded;
            LOGGER.info("Loaded keystore {} type {} alias {}", keystoreFile, keystoreType, alias);
        } catch (KeyStoreLoadException e) {
            throw e;
        } catch (IOException | GeneralSecurityException e) {
            throw failure("keystore could not be loaded", e);
        }
    }

    private void validateConfiguration() {
        if (keystoreFile == null) {
            throw failure("path is not configured");
        }
        if (!keystoreFile.exists() || !keystoreFile.isReadable()) {
            throw failure("file does not exist or is not readable");
        }
        if (keystorePassword == null || keystorePassword.isBlank()) {
            throw failure("password is blank");
        }
        if (keystoreType == null || keystoreType.isBlank()) {
            throw failure("type is blank");
        }
        if (alias == null || alias.isBlank()) {
            throw failure("alias is blank");
        }
    }

    private KeyStoreLoadException failure(String reason) {
        return new KeyStoreLoadException(message(reason));
    }

    private KeyStoreLoadException failure(String reason, Throwable cause) {
        return new KeyStoreLoadException(message(reason), cause);
    }

    private String message(String reason) {
        return "Unable to load SAML keystore: " + reason
                + "; path=" + keystoreFile
                + ", type=" + keystoreType
                + ", alias=" + alias;
    }

    public <T> T withKeyStore(KeyStoreAccess<T> access) {
        if (keyStore == null) {
            throw failure("keystore is not loaded");
        }
        try {
            return access.use(keyStore);
        } catch (KeyStoreLoadException e) {
            throw e;
        } catch (Exception e) {
            throw failure("keystore operation failed", e);
        }
    }

    public byte[] encodeWithTrustCertificate(byte[] certificate, String certificateAlias) {
        return withKeyStore(store -> KeyStoreUtil.addTrustCertificateAndEncode(
                store, keystoreType, keystorePassword, certificate, certificateAlias));
    }

    public byte[] encodeWithTrustCertificate(X509Certificate certificate, String certificateAlias) {
        return withKeyStore(store -> KeyStoreUtil.addTrustCertificateAndEncode(
                store, keystoreType, keystorePassword, certificate, certificateAlias));
    }

    public KeyStore getKeyStore() {
        return keyStore;
    }

    public String getEntityName() {
        return entityName;
    }

    public void setEntityName(String entityName) {
        this.entityName = entityName;
    }

    public Resource getKeystoreFile() {
        return keystoreFile;
    }

    public void setKeystoreFile(Resource keystoreFile) {
        this.keystoreFile = keystoreFile;
    }

    public String getKeystorePassword() {
        return keystorePassword;
    }

    public void setKeystorePassword(String keystorePassword) {
        this.keystorePassword = keystorePassword;
    }

    public String getKeystoreType() {
        return keystoreType;
    }

    public void setKeystoreType(String keystoreType) {
        this.keystoreType = keystoreType;
    }

    public String getAlias() {
        return alias;
    }

    public void setAlias(String alias) {
        this.alias = alias;
    }

    public boolean isLoaded() {
        return keyStore != null;
    }

    @Override
    public String toString() {
        return "KeyStoreLoader [entityName=" + entityName
                + ", keystoreFile=" + keystoreFile
                + ", keystoreType=" + keystoreType
                + ", alias=" + alias
                + ", loaded=" + isLoaded() + "]";
    }
}
