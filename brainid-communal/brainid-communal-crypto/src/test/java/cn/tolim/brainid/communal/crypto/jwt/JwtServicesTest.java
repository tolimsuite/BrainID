package cn.tolim.brainid.communal.crypto.jwt;

import cn.tolim.spissatus4j.contract.algorithm.AlgorithmId;
import cn.tolim.spissatus4j.contract.algorithm.KeyUsage;
import cn.tolim.spissatus4j.contract.api.Spissatus;
import cn.tolim.spissatus4j.contract.key.KeyDescriptor;
import cn.tolim.spissatus4j.contract.key.KeyGenerationRequest;
import cn.tolim.spissatus4j.contract.key.KeyType;
import cn.tolim.spissatus4j.contract.policy.CallerContext;
import cn.tolim.spissatus4j.core.builder.SpissatusBuilders;
import com.nimbusds.jose.*;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServicesTest {

    private static final String KEY_ID = "test-rsa";

    private JWK signingKey;

    private static JWK generatedRsaJwk() {
        Spissatus spissatus = SpissatusBuilders.builder()
                .setting("spissatus.key.provider", "memory")
                .setting("spissatus.key.retain.versions", "10")
                .build();
        CallerContext caller = CallerContext.system();
        KeyDescriptor descriptor = spissatus.keyManager().generate(
                KeyGenerationRequest.builder(KeyType.RSA, AlgorithmId.RSA_PSS,
                                Set.of(KeyUsage.SIGN, KeyUsage.VERIFY))
                        .keyBits(2048)
                        .build(), caller);
        PrivateKey privateKey = spissatus.keyManager().privateKey(descriptor.keyId(),
                descriptor.version(), KeyUsage.SIGN, caller);
        PublicKey publicKey = spissatus.keyManager().publicKey(descriptor.keyId(),
                descriptor.version(), KeyUsage.VERIFY, caller);
        return new RSAKey.Builder((RSAPublicKey) publicKey)
                .privateKey((RSAPrivateKey) privateKey)
                .keyID(KEY_ID)
                .build();
    }

    @BeforeEach
    void generateSigningKey() {
        signingKey = generatedRsaJwk();
    }

    @Test
    void rs256AndPs256SignAndVerify() throws Exception {
        DefaultJwtSigningAndValidationService service =
                new DefaultJwtSigningAndValidationService(Map.of(KEY_ID, signingKey));
        service.setDefaultSignerKeyId(KEY_ID);
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer("https://issuer.brainid.test")
                .subject("alice")
                .audience("client-1")
                .issueTime(Date.from(Instant.now()))
                .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .build();

        for (JWSAlgorithm algorithm : new JWSAlgorithm[]{
                JWSAlgorithm.RS256, JWSAlgorithm.PS256}) {
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(algorithm).keyID(KEY_ID).build(), claims);
            service.signJwt(jwt, algorithm);

            SignedJWT parsed = SignedJWT.parse(jwt.serialize());
            assertTrue(service.validateSignature(parsed));
            assertEquals("alice", parsed.getJWTClaimsSet().getSubject());
        }
    }

    @Test
    void rsaOaepJweEncryptsAndDecrypts() throws Exception {
        DefaultJwtEncryptionAndDecryptionService service =
                new DefaultJwtEncryptionAndDecryptionService(Map.of(KEY_ID, signingKey));
        service.setDefaultEncryptionKeyId(KEY_ID);
        service.setDefaultDecryptionKeyId(KEY_ID);
        service.setDefaultAlgorithm(JWEAlgorithm.RSA_OAEP_256);
        JWEHeader header = new JWEHeader.Builder(
                JWEAlgorithm.RSA_OAEP_256, EncryptionMethod.A256GCM)
                .keyID(KEY_ID)
                .contentType("JWT")
                .build();
        JWEObject jwe = new JWEObject(header, new Payload("{\"sub\":\"alice\"}"));

        service.encryptJwt(jwe);
        JWEObject parsed = JWEObject.parse(jwe.serialize());
        service.decryptJwt(parsed);

        assertEquals("{\"sub\":\"alice\"}", parsed.getPayload().toString());
    }
}
