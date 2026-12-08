package cn.tolim.brainid.protocol.oauth2.jwt;

import java.util.List;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.crypto.signature.RsaPublicKeyJwk;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSelector;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.Base64URL;

public final class CryptoJwkSource implements JWKSource<SecurityContext> {

    private static final int KEY_BITS = 2048;

    private final ImmutableJWKSet<SecurityContext> jwkSet;

    public CryptoJwkSource(CryptoFacade crypto, String signingKeyId) {
        crypto.signatures().ensureRsaKey(signingKeyId, KEY_BITS);
        RsaPublicKeyJwk jwk = crypto.signatures().publicKeyJwk(signingKeyId);
        RSAKey rsaKey = new RSAKey.Builder(Base64URL.from(jwk.modulus()), Base64URL.from(jwk.exponent()))
                .keyID(jwk.keyId())
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();
        this.jwkSet = new ImmutableJWKSet<>(new JWKSet(rsaKey));
    }

    @Override
    public List<JWK> get(JWKSelector jwkSelector, SecurityContext context) {
        return this.jwkSet.get(jwkSelector, context);
    }
}