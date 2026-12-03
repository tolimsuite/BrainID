package cn.tolim.brainid.communal.crypto.keystore;

import java.security.KeyStore;

@FunctionalInterface
public interface KeyStoreAccess<T> {

    T use(KeyStore keyStore) throws Exception;
}
