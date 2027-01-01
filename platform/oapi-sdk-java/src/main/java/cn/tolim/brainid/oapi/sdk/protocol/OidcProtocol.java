package cn.tolim.brainid.oapi.sdk.protocol;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.config.ProtocolType;
import cn.tolim.brainid.oapi.sdk.crypto.Crypto;
import cn.tolim.brainid.oapi.sdk.crypto.HttpSupport;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.crypto.JwtCodec;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.error.ServerError;
import cn.tolim.brainid.oapi.sdk.error.TokenExchangeError;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import cn.tolim.brainid.oapi.sdk.model.Session;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** OIDC authorization code + PKCE (S256) protocol implementation. */
public class OidcProtocol implements Protocol {
    @Override
    public ProtocolType type() {
        return ProtocolType.OIDC;
    }

    @Override
    public LoginStartResult startLogin(ProtocolContext context, String redirectAfter) {
        Config config = context.getConfig();
        String safeRedirect = ProtocolSupport.sanitizeRedirectAfter(redirectAfter);
        String state = Crypto.randomToken(32);
        String nonce = Crypto.randomToken(32);
        String codeVerifier = Crypto.randomToken(32);
        String codeChallenge = Crypto.sha256Base64Url(codeVerifier);
        long now = context.now();
        PendingLogin pending = new PendingLogin(
                state,
                nonce,
                codeVerifier,
                safeRedirect,
                now,
                now + config.getPendingLoginTtlSeconds(),
                null,
                Crypto.sha256Hex(state));
        context.savePending(pending);
        Map<String, String> params = new LinkedHashMap<>();
        params.put("response_type", "code");
        params.put("client_id", config.getClientId());
        params.put("redirect_uri", config.getRedirectUri());
        params.put("scope", String.join(" ", config.getScopes()));
        params.put("state", state);
        params.put("nonce", nonce);
        params.put("code_challenge", codeChallenge);
        params.put("code_challenge_method", "S256");
        String url = config.getAuthorizationEndpoint() + "?" + UrlCodec.buildQuery(params);
        return new LoginStartResult(url, state);
    }

    @Override
    public AuthResult handleCallback(ProtocolContext context, Map<String, String> params,
                                     String loginStateCookie) {
        Config config = context.getConfig();
        Map<String, String> input = params == null ? Collections.emptyMap() : params;
        if (input.containsKey("error") && input.get("error") != null) {
            String error = input.get("error");
            String description = input.get("error_description");
            String message = "authorization error: " + error;
            if (description != null && !description.isEmpty()) {
                message += " (" + description + ")";
            }
            throw new InvalidRequest(message);
        }
        String code = input.get("code");
        String state = input.get("state");
        if (code == null || code.isEmpty() || state == null || state.isEmpty()) {
            throw new InvalidRequest("missing code or state");
        }
        PendingLogin pending = context.consumePending(state);
        if (pending == null) {
            throw new InvalidRequest("invalid or expired state");
        }
        if (pending.getExpiresAt() <= context.now()) {
            throw new InvalidRequest("expired state");
        }
        ProtocolSupport.verifyPendingStateCookie(pending, loginStateCookie);
        Map<String, String> form = new LinkedHashMap<>();
        form.put("grant_type", "authorization_code");
        form.put("code", code);
        form.put("redirect_uri", config.getRedirectUri());
        form.put("code_verifier", pending.getCodeVerifier());
        String basic = Base64.getEncoder().encodeToString(
                (config.getClientId() + ":" + config.getClientSecret()).getBytes(StandardCharsets.UTF_8));
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Authorization", "Basic " + basic);
        headers.put("Content-Type", "application/x-www-form-urlencoded");
        headers.put("Accept", "application/json");
        HttpSupport.Result tokenResult;
        try {
            tokenResult = context.getHttp().post(config.getTokenEndpoint(),
                    UrlCodec.buildQuery(form).getBytes(StandardCharsets.UTF_8), headers);
        } catch (HttpSupport.TransportException e) {
            throw new ServerError("token endpoint request failed");
        }
        if (!tokenResult.isSuccessful()) {
            String error = null;
            String errorDescription = null;
            try {
                Map<String, Object> body = Json.asObject(Json.parse(tokenResult.text()));
                if (body != null) {
                    error = Json.asString(body.get("error"));
                    errorDescription = Json.asString(body.get("error_description"));
                }
            } catch (RuntimeException ignored) {
                // Only the status is exposed when the error body is not JSON.
            }
            throw new TokenExchangeError(tokenResult.status(), error, errorDescription);
        }
        Map<String, Object> tokenBody;
        try {
            tokenBody = Json.asObject(Json.parse(tokenResult.text()));
        } catch (RuntimeException e) {
            tokenBody = null;
        }
        if (tokenBody == null) {
            throw new TokenExchangeError(tokenResult.status(), "invalid_token_response",
                    "token response is not a JSON object");
        }
        String idToken = Json.asString(tokenBody.get("id_token"));
        if (idToken == null || idToken.isEmpty()) {
            throw new TokenExchangeError(tokenResult.status(), "invalid_token_response",
                    "missing id_token");
        }
        String accessToken = Json.asString(tokenBody.get("access_token"));
        if (accessToken == null) {
            accessToken = "";
        }
        String refreshToken = Json.asString(tokenBody.get("refresh_token"));
        if (refreshToken != null && refreshToken.isEmpty()) {
            refreshToken = null;
        }
        Map<String, Object> claims = verifyIdToken(context, idToken, pending.getNonce());
        String subject = Json.asString(claims.get("sub"));
        if (subject == null || subject.isEmpty()) {
            throw new InvalidToken("missing subject");
        }
        String sid = null;
        Object sidValue = claims.get("sid");
        if (sidValue instanceof String sidString && !sidString.isEmpty()) {
            sid = sidString;
        }
        Session session = context.createAndSaveSession(
                subject, sid, idToken, accessToken, refreshToken, claims);
        String redirectAfter = pending.getRedirectAfter();
        if (redirectAfter == null || redirectAfter.isEmpty()) {
            redirectAfter = "/";
        }
        return new AuthResult(session, redirectAfter);
    }

    /** Verifies an ID token (RS256, iss, aud, sub, exp, iat, nonce) and returns its claims. */
    public static Map<String, Object> verifyIdToken(ProtocolContext context, String idToken,
                                                    String expectedNonce) {
        Config config = context.getConfig();
        JwtCodec.DecodedJwt jwt = JwtCodec.decode(idToken);
        if (!"RS256".equals(jwt.headerString("alg"))) {
            throw new InvalidToken("unsupported jwt algorithm");
        }
        context.getJwksClient().verify(jwt, config.getAppJwksUri());
        Map<String, Object> claims = jwt.payload();
        ProtocolSupport.validateIssuer(claims, config.getIssuer());
        ProtocolSupport.validateAudience(claims, config.getClientId());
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
        Object nonceValue = claims.get("nonce");
        if (!(nonceValue instanceof String nonce) || expectedNonce == null || !nonce.equals(expectedNonce)) {
            throw new InvalidToken("nonce mismatch");
        }
        return new LinkedHashMap<>(claims);
    }
}
