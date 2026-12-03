package cn.tolim.brainid.communal.crypto.keystore;

import org.springframework.core.io.Resource;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.RSAPublicKeySpec;

public final class KeyPairLoader {

    private KeyPairLoader() {
    }

    public static KeyPair loadRsaKeyPair(Resource resource, char[] storePassword,
                                         String alias, char[] keyPassword) {
        try {
            KeyStore store = KeyStoreUtil.loadKeyStore(resource, storePassword, KeyStoreType.JKS);
            PrivateKey privateKey = KeyStoreUtil.getPrivateKey(store, alias, keyPassword);
            if (!(privateKey instanceof RSAPrivateCrtKey rsaPrivateKey)) {
                throw new KeyStoreLoadException(
                        "Alias is not an RSA private key; path=" + resource + ", alias=" + alias);
            }
            PublicKey publicKey = KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(
                            rsaPrivateKey.getModulus(), rsaPrivateKey.getPublicExponent()));
            return new KeyPair(publicKey, rsaPrivateKey);
        } catch (KeyStoreLoadException e) {
            throw e;
        } catch (Exception e) {
            throw new KeyStoreLoadException(
                    "Unable to load RSA key pair; path=" + resource + ", alias=" + alias, e);
        }
    }
}
