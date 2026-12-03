package cn.tolim.brainid.communal.protocol.oauth20.provider.token.store;

import cn.tolim.brainid.communal.crypto.keystore.KeyPairLoader;
import org.springframework.core.io.Resource;

import java.security.KeyPair;

public class KeyStoreKeyFactory {

    private Resource resource;

    private char[] password;

    public KeyStoreKeyFactory(Resource resource, char[] password) {
        this.resource = resource;
        this.password = password;
    }

    public KeyPair getKeyPair(String alias) {
        return getKeyPair(alias, password);
    }

    public KeyPair getKeyPair(String alias, char[] password) {
        return KeyPairLoader.loadRsaKeyPair(resource, this.password, alias, password);
    }

}
