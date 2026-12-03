package cn.tolim.brainid.communal.crypto.jwt;

import com.nimbusds.jose.EncryptionMethod;
import com.nimbusds.jose.JWEAlgorithm;
import com.nimbusds.jose.JWEObject;
import com.nimbusds.jose.jwk.JWK;

import java.util.Collection;
import java.util.Map;

public interface JwtEncryptionAndDecryptionService {

    public void encryptJwt(JWEObject jwt);

    public void decryptJwt(JWEObject jwt);

    public Map<String, JWK> getAllPublicKeys();

    public Collection<JWEAlgorithm> getAllEncryptionAlgsSupported();

    public Collection<EncryptionMethod> getAllEncryptionEncsSupported();

}
