package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.config.ProtocolType;
import cn.tolim.brainid.oapi.sdk.crypto.Crypto;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.crypto.JwtCodec;
import cn.tolim.brainid.oapi.sdk.crypto.PemSupport;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.ConfigError;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.Session;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.util.LinkedHashMap;
import java.util.Map;

/** BrainID JWT protocol (trusted id_token with app-configured public key). */
public class JwtProtocol implements Protocol {
    private final RSAPublicKey publicKey;

    public JwtProtocol() {
        this.publicKey = null;
    }

    private RSAPublicKey resolveKey(Config config) {
        if (publicKey != null) {
            return publicKey;
        }
        try {
            return PemSupport.parseRsaPublicKey(config.getJwtPublicKey());
        } catch (RuntimeException e) {
            throw new ConfigError("invalid jwt_public_key");
        }
    }

    @Override
    public ProtocolType type() {
        return ProtocolType.JWT;
    }

    @Override
    public LoginStartResult startLogin(ProtocolContext context, String redirectAfter) {
        Config config = context.getConfig();
        String url = config.getUnifiedLoginEndpoint();
        if (ProtocolSupport.isSafeRedirectAfter(redirectAfter)) {
            url += "?target_url=" + UrlCodec.encode(redirectAfter);
        }
        return new LoginStartResult(url, Crypto.randomToken(32));
    }

    @Override
    public AuthResult handleCallback(ProtocolContext context, Map<String, String> params) {
        Map<String, String> input = params == null ? Map.of() : params;
        String token = input.get("id_token");
        if (token == null || token.trim().isEmpty()) {
            throw new InvalidRequest("missing id_token");
        }
        Config config = context.getConfig();
        JwtCodec.DecodedJwt jwt;
        try {
            jwt = JwtCodec.decode(token);
        } catch (InvalidToken e) {
            throw e;
        }
        if (!"RS256".equals(jwt.headerString("alg"))) {
            throw new InvalidToken("unsupported jwt algorithm");
        }
        RSAPublicKey key = resolveKey(config);
        boolean valid;
        try {
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(key);
            verifier.update(jwt.signingInput());
            valid = verifier.verify(jwt.signature());
        } catch (Exception e) {
            throw new InvalidToken("signature verification failed");
        }
        if (!valid) {
            throw new InvalidToken("signature verification failed");
        }
        Map<String, Object> claims = jwt.payload();
        ProtocolSupport.validateIssuer(claims, config.getJwtIssuer());
        ProtocolSupport.validateAudience(claims, config.getAppCode());
        String subject = Json.asString(claims.get("sub"));
        if (subject == null || subject.isEmpty()) {
            throw new InvalidToken("missing subject");
        }
        Double exp = ProtocolSupport.numericClaim(claims, "exp");
        if (exp == null) {
            throw new InvalidToken("missing exp");
        }
        double now = (double) context.now();
        double skew = (double) config.getClockSkewSeconds();
        if (!(now - skew < exp)) {
            throw new InvalidToken("token expired");
        }
        if (claims.containsKey("iat")) {
            Double iat = ProtocolSupport.numericClaim(claims, "iat");
            if (iat == null) {
                throw new InvalidToken("invalid iat");
            }
            if (iat > now + skew) {
                throw new InvalidToken("iat in future");
            }
        }
        String sid = null;
        Object sidValue = claims.get("sid");
        if (sidValue instanceof String sidString && !sidString.isEmpty()) {
            sid = sidString;
        }
        Session session = context.createAndSaveSession(
                subject, sid, token, "", null, new LinkedHashMap<>(claims));
        String redirectAfter = ProtocolSupport.sanitizeRedirectAfter(input.get("target_url"));
        return new AuthResult(session, redirectAfter);
    }
}
