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
import cn.tolim.brainid.oapi.sdk.error.StorageError;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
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
        String state = Crypto.randomToken(32);
        String nonce = Crypto.randomToken(32);
        long now = context.now();
        String safeRedirect = ProtocolSupport.sanitizeRedirectAfter(redirectAfter);
        context.savePending(new PendingLogin(
                state,
                nonce,
                null,
                safeRedirect,
                now,
                now + config.getPendingLoginTtlSeconds(),
                null,
                Crypto.sha256Hex(state)));
        StringBuilder url = new StringBuilder(config.getUnifiedLoginEndpoint());
        url.append("?nonce=").append(UrlCodec.encode(nonce));
        if (ProtocolSupport.isSafeRedirectAfter(redirectAfter)) {
            url.append("&target_url=").append(UrlCodec.encode(redirectAfter));
        }
        return new LoginStartResult(url.toString(), state);
    }

    @Override
    public AuthResult handleCallback(ProtocolContext context, Map<String, String> params,
                                     String loginStateCookie) {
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
        String jti = Json.asString(claims.get("jti"));
        if (jti == null || jti.trim().isEmpty()) {
            throw new InvalidToken("missing jti");
        }

        // A state cookie must match the pending login started by this SDK. Callbacks without
        // a matching pending login (IdP/portal-initiated) require explicit opt-in.
        String cookieHash = ProtocolSupport.pendingCookieHash(loginStateCookie);
        PendingLogin pending = cookieHash == null
                ? null : context.consumePendingByStateCookieHash(cookieHash);
        String redirectAfter;
        if (pending != null) {
            if (pending.getExpiresAt() <= context.now()) {
                throw new InvalidRequest("expired login state");
            }
            String nonce = Json.asString(claims.get("nonce"));
            if (nonce == null || pending.getNonce() == null
                    || !Crypto.constantTimeEquals(nonce, pending.getNonce())) {
                throw new InvalidToken("nonce mismatch");
            }
            String requested = ProtocolSupport.sanitizeRedirectAfter(input.get("target_url"));
            if (!"/".equals(requested)) {
                redirectAfter = requested;
            } else if (pending.getRedirectAfter() != null && !pending.getRedirectAfter().isEmpty()) {
                redirectAfter = pending.getRedirectAfter();
            } else {
                redirectAfter = "/";
            }
        } else if (config.isJwtAllowUnsolicited()) {
            if (claims.containsKey("nonce")) {
                throw new InvalidToken("nonce is not allowed in unsolicited id_token");
            }
            redirectAfter = ProtocolSupport.sanitizeRedirectAfter(input.get("target_url"));
        } else {
            throw new InvalidRequest("missing or expired login state");
        }

        boolean fresh;
        try {
            fresh = context.getRevocationStore().markJtiSeen(
                    jti, config.getRevocationTtlSeconds());
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("revocation store failure", e);
        }
        if (!fresh) {
            throw new InvalidToken("replayed id_token");
        }

        String sid = null;
        Object sidValue = claims.get("sid");
        if (sidValue instanceof String sidString && !sidString.isEmpty()) {
            sid = sidString;
        }
        Session session = context.createAndSaveSession(
                subject, sid, token, "", null, new LinkedHashMap<>(claims));
        return new AuthResult(session, redirectAfter);
    }
}
