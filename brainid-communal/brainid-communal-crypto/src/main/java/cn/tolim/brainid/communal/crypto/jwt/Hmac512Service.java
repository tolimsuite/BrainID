package cn.tolim.brainid.communal.crypto.jwt;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import com.nimbusds.jose.*;
import com.nimbusds.jose.jca.JCAContext;
import com.nimbusds.jose.util.Base64URL;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.util.Set;

public class Hmac512Service {

    public static final String BRAINID_AUTH_JWK = "brainid_auth_jwk";

    private static final int MIN_SECRET_BYTES = 64;

    private final HmacSigner signer;
    private final HmacVerifier verifier;

    public Hmac512Service(String secretString) throws JOSEException {
        if (secretString == null || secretString.isBlank()) {
            throw new JOSEException("HS512 secret must not be blank");
        }
        byte[] secret = secretString.getBytes(StandardCharsets.UTF_8);
        if (secret.length < MIN_SECRET_BYTES) {
            throw new JOSEException("HS512 secret must be at least " + MIN_SECRET_BYTES + " bytes");
        }
        this.signer = new HmacSigner(secret);
        this.verifier = new HmacVerifier(secret);
    }

    public String sign(Payload payload) {
        if (payload == null) {
            throw new IllegalArgumentException("JWT payload must not be null");
        }
        JWSObject jwsObject = new JWSObject(
                new JWSHeader.Builder(JWSAlgorithm.HS512).keyID(BRAINID_AUTH_JWK).build(), payload);
        try {
            jwsObject.sign(signer);
        } catch (JOSEException e) {
            throw new IllegalStateException("HS512 signing failed", e);
        }
        return jwsObject.serialize();
    }

    public String sign(String payload) {
        if (payload == null) {
            throw new IllegalArgumentException("JWT payload must not be null");
        }
        return sign(new Payload(payload));
    }

    public boolean verify(String jwt) {
        if (jwt == null || jwt.isBlank()) {
            return false;
        }
        try {
            JWSObject jwsObject = JWSObject.parse(jwt);
            if (!JWSAlgorithm.HS512.equals(jwsObject.getHeader().getAlgorithm())) {
                return false;
            }
            return jwsObject.verify(verifier);
        } catch (ParseException | JOSEException e) {
            return false;
        }
    }

    private static final class HmacSigner implements JWSSigner {

        private final byte[] secret;

        private HmacSigner(byte[] secret) {
            this.secret = secret;
        }

        @Override
        public Base64URL sign(JWSHeader header, byte[] signingInput) throws JOSEException {
            if (!JWSAlgorithm.HS512.equals(header.getAlgorithm())) {
                throw new JOSEException("Only HS512 is supported");
            }
            return Base64URL.encode(CryptoFacade.hmac("HmacSHA512", secret, signingInput));
        }

        @Override
        public Set<JWSAlgorithm> supportedJWSAlgorithms() {
            return Set.of(JWSAlgorithm.HS512);
        }

        @Override
        public JCAContext getJCAContext() {
            return new JCAContext();
        }
    }

    private static final class HmacVerifier implements JWSVerifier {

        private final byte[] secret;

        private HmacVerifier(byte[] secret) {
            this.secret = secret;
        }

        @Override
        public boolean verify(JWSHeader header, byte[] signingInput, Base64URL signature)
                throws JOSEException {
            if (!JWSAlgorithm.HS512.equals(header.getAlgorithm())) {
                return false;
            }
            return CryptoFacade.verifyHmac("HmacSHA512", secret, signingInput, signature.decode());
        }

        @Override
        public Set<JWSAlgorithm> supportedJWSAlgorithms() {
            return Set.of(JWSAlgorithm.HS512);
        }

        @Override
        public JCAContext getJCAContext() {
            return new JCAContext();
        }
    }
}
