package cn.tolim.brainid.oapi.sdk.auth;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.Crypto;
import cn.tolim.brainid.oapi.sdk.crypto.HttpSupport;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.crypto.JwksClient;
import cn.tolim.brainid.oapi.sdk.crypto.JwtCodec;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.BaseException;
import cn.tolim.brainid.oapi.sdk.error.ConfigError;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.error.ServerError;
import cn.tolim.brainid.oapi.sdk.error.StorageError;
import cn.tolim.brainid.oapi.sdk.error.TokenExchangeError;
import cn.tolim.brainid.oapi.sdk.model.AuthResult;
import cn.tolim.brainid.oapi.sdk.model.AuthenticatedPrincipal;
import cn.tolim.brainid.oapi.sdk.model.Request;
import cn.tolim.brainid.oapi.sdk.model.HttpResponse;
import cn.tolim.brainid.oapi.sdk.model.LoginStartResult;
import cn.tolim.brainid.oapi.sdk.model.LogoutOutcome;
import cn.tolim.brainid.oapi.sdk.model.LogoutTokenOutcome;
import cn.tolim.brainid.oapi.sdk.model.PendingLogin;
import cn.tolim.brainid.oapi.sdk.model.Session;
import cn.tolim.brainid.oapi.sdk.store.InMemoryPendingLoginStore;
import cn.tolim.brainid.oapi.sdk.store.InMemoryRevocationStore;
import cn.tolim.brainid.oapi.sdk.store.InMemorySessionStore;
import cn.tolim.brainid.oapi.sdk.store.PendingLoginStore;
import cn.tolim.brainid.oapi.sdk.store.RevocationStore;
import cn.tolim.brainid.oapi.sdk.store.SessionStore;
import cn.tolim.brainid.oapi.sdk.protocol.OidcProtocol;
import cn.tolim.brainid.oapi.sdk.protocol.Protocol;
import cn.tolim.brainid.oapi.sdk.protocol.ProtocolContext;
import cn.tolim.brainid.oapi.sdk.protocol.ProtocolRegistry;
import cn.tolim.brainid.oapi.sdk.protocol.ProtocolSupport;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Core BrainID authentication, logout and session verification engine.
 *
 * <p>Thread-safe when using the default thread-safe in-memory stores or equivalent
 * thread-safe custom stores.</p>
 */
public class Auth {
    private static final int MAX_LOGOUT_BODY_BYTES = 128 * 1024;
    private static final String BACKCHANNEL_LOGOUT_EVENT =
            "http://schemas.openid.net/event/backchannel-logout";
    private static final Pattern BEARER_PATTERN = Pattern.compile("^Bearer\\s+(.+)$", Pattern.CASE_INSENSITIVE);

    private final Config config;
    private final SessionStore sessionStore;
    private final RevocationStore revocationStore;
    private final PendingLoginStore pendingLoginStore;
    private final Clock clock;
    private final HttpSupport http;
    private final JwksClient jwksClient;
    private final ProtocolContext protocolContext;
    private final Protocol protocol;

    public Auth(Config config) {
        this(config, Clock.systemUTC());
    }

    public Auth(Config config, Clock clock) {
        this(config,
                new InMemorySessionStore(),
                alignedRevocationStore(clock),
                alignedPendingLoginStore(clock),
                clock);
    }

    public Auth(Config config, SessionStore sessionStore, RevocationStore revocationStore,
                       PendingLoginStore pendingLoginStore) {
        this(config, sessionStore, revocationStore, pendingLoginStore, Clock.systemUTC());
    }

    public Auth(Config config, SessionStore sessionStore, RevocationStore revocationStore,
                       PendingLoginStore pendingLoginStore, Clock clock) {
        if (config == null) {
            throw new ConfigError("config is required");
        }
        this.config = config;
        this.clock = clock == null ? Clock.systemUTC() : clock;
        if (revocationStore instanceof InMemoryRevocationStore memory) {
            memory.setClock(this.clock);
        }
        if (pendingLoginStore instanceof InMemoryPendingLoginStore memory) {
            memory.setClock(this.clock);
        }
        this.sessionStore = sessionStore == null ? new InMemorySessionStore() : sessionStore;
        this.revocationStore = revocationStore == null ? new InMemoryRevocationStore(this.clock) : revocationStore;
        this.pendingLoginStore = pendingLoginStore == null
                ? new InMemoryPendingLoginStore(this.clock) : pendingLoginStore;
        this.http = new HttpSupport(config.getHttpTimeoutSeconds());
        this.jwksClient = new JwksClient(this.http, this.clock, config.getJwksCacheTtlSeconds());
        this.protocolContext = new ProtocolContext(
                this.config,
                this.sessionStore,
                this.revocationStore,
                this.pendingLoginStore,
                this.clock,
                this.http,
                this.jwksClient);
        this.protocol = ProtocolRegistry.create(this.config.getProtocol());
    }

    private static InMemoryRevocationStore alignedRevocationStore(Clock clock) {
        return new InMemoryRevocationStore(clock == null ? Clock.systemUTC() : clock);
    }

    private static InMemoryPendingLoginStore alignedPendingLoginStore(Clock clock) {
        return new InMemoryPendingLoginStore(clock == null ? Clock.systemUTC() : clock);
    }

    public static Builder builder(Config config) {
        return new Builder(config);
    }

    public Config getConfig() {
        return config;
    }

    public SessionStore getSessionStore() {
        return sessionStore;
    }

    public RevocationStore getRevocationStore() {
        return revocationStore;
    }

    public PendingLoginStore getPendingLoginStore() {
        return pendingLoginStore;
    }

    private long now() {
        return clock.instant().getEpochSecond();
    }

    // ---------------------------------------------------------------------
    // Login flow (dispatched by configured protocol)
    // ---------------------------------------------------------------------

    public LoginStartResult startLogin() {
        return startLogin(null);
    }

    public LoginStartResult startLogin(String redirectAfter) {
        return protocol.startLogin(protocolContext, redirectAfter);
    }

    public static String sanitizeRedirectAfter(String redirectAfter) {
        return ProtocolSupport.sanitizeRedirectAfter(redirectAfter);
    }

    public AuthResult handleCallback(Map<String, String> params) {
        return handleCallback(params, null);
    }

    /**
     * Handles a login callback using the configured protocol and the raw value of the
     * browser-bound login state cookie ({@code login_state_cookie_name}).
     */
    public AuthResult handleCallback(Map<String, String> params, String loginStateCookie) {
        return protocol.handleCallback(protocolContext, params, loginStateCookie);
    }

    /** Verifies an OIDC ID token (RS256, iss, aud, sub, exp, iat, nonce) and returns its claims. */
    public Map<String, Object> verifyIdToken(String idToken, String expectedNonce) {
        return OidcProtocol.verifyIdToken(protocolContext, idToken, expectedNonce);
    }

    // ---------------------------------------------------------------------
    // Local session authentication / bearer validation
    // ---------------------------------------------------------------------

    public Session authenticateSession(String sessionId) {
        if (sessionId == null || sessionId.isEmpty()) {
            return null;
        }
        Session session;
        try {
            session = sessionStore.findById(sessionId);
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("session store failure", e);
        }
        if (session == null) {
            return null;
        }
        long now = now();
        if (session.isExpired(now)) {
            deleteSessionQuietly(sessionId);
            return null;
        }
        try {
            if (session.getSid() != null && !session.getSid().isEmpty()
                    && revocationStore.revokedSid(session.getSid())) {
                deleteSessionQuietly(sessionId);
                return null;
            }
            for (String alias : session.subjectAliases()) {
                if (revocationStore.revokedSubject(alias)) {
                    deleteSessionQuietly(sessionId);
                    return null;
                }
            }
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("revocation store failure", e);
        }
        if (config.isIntrospectionEnabled()) {
            Map<String, Object> introspection = introspectToken(session.getAccessToken());
            if (introspection == null || !Boolean.TRUE.equals(introspection.get("active"))) {
                deleteSessionQuietly(sessionId);
                return null;
            }
        }
        session.setLastAccessedAt(now);
        try {
            sessionStore.save(session);
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("session store failure", e);
        }
        return session;
    }

    private void deleteSessionQuietly(String sessionId) {
        try {
            sessionStore.deleteById(sessionId);
        } catch (RuntimeException ignored) {
            // Failure to clean up must not turn an invalid session into a valid one.
        }
    }

    public Map<String, Object> verifyBearerToken(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        try {
            boolean jwtShape = token.split("\\.", -1).length == 3;
            if (jwtShape) {
                return verifyJwtBearer(token);
            }
            if (!config.isIntrospectionEnabled()) {
                return null;
            }
            Map<String, Object> introspection = introspectToken(token);
            if (introspection == null || !Boolean.TRUE.equals(introspection.get("active"))) {
                return null;
            }
            return new LinkedHashMap<>(introspection);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Map<String, Object> verifyJwtBearer(String token) {
        JwtCodec.DecodedJwt jwt = JwtCodec.decode(token);
        if (!"RS256".equals(jwt.headerString("alg"))) {
            return null;
        }
        try {
            jwksClient.verify(jwt, config.getAppJwksUri());
        } catch (RuntimeException e) {
            return null;
        }
        Map<String, Object> claims = jwt.payload();
        try {
            validateIssuer(claims);
            validateAudience(claims);
            Double exp = Json.asDouble(claims.get("exp"));
            if (exp == null) {
                return null;
            }
            double now = (double) now();
            double skew = (double) config.getClockSkewSeconds();
            if (!(now - skew < exp)) {
                return null;
            }
            if (claims.containsKey("nbf")) {
                Double nbf = Json.asDouble(claims.get("nbf"));
                if (nbf == null || nbf > now + skew) {
                    return null;
                }
            }
        } catch (InvalidToken e) {
            return null;
        }
        Object sidValue = claims.get("sid");
        if (sidValue instanceof String sid && !sid.isEmpty() && revocationStore.revokedSid(sid)) {
            return null;
        }
        Object subValue = claims.get("sub");
        if (subValue instanceof String sub && !sub.isEmpty() && revocationStore.revokedSubject(sub)) {
            return null;
        }
        Object jtiValue = claims.get("jti");
        if (jtiValue instanceof String jti && !jti.isEmpty() && revocationStore.revokedJti(jti)) {
            return null;
        }
        if (config.isIntrospectionEnabled()) {
            Map<String, Object> introspection = introspectToken(token);
            if (introspection == null || !Boolean.TRUE.equals(introspection.get("active"))) {
                return null;
            }
        }
        return new LinkedHashMap<>(claims);
    }

    /** Calls the introspection endpoint; returns null on any transport/HTTP/JSON failure (fail closed). */
    public Map<String, Object> introspectToken(String token) {
        try {
            Map<String, String> form = new LinkedHashMap<>();
            form.put("token", token == null ? "" : token);
            form.put("token_type_hint", "access_token");
            String basic = Base64.getEncoder().encodeToString(
                    (config.getClientId() + ":" + config.getClientSecret()).getBytes(StandardCharsets.UTF_8));
            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Authorization", "Basic " + basic);
            headers.put("Content-Type", "application/x-www-form-urlencoded");
            headers.put("Accept", "application/json");
            HttpSupport.Result result = http.post(config.getIntrospectionEndpoint(),
                    UrlCodec.buildQuery(form).getBytes(StandardCharsets.UTF_8), headers);
            if (!result.isSuccessful()) {
                return null;
            }
            Map<String, Object> body = Json.asObject(Json.parse(result.text()));
            if (body == null) {
                return null;
            }
            return body;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void validateIssuer(Map<String, Object> claims) {
        Object issValue = claims.get("iss");
        if (!(issValue instanceof String iss)) {
            throw new InvalidToken("issuer mismatch");
        }
        String normalized = iss;
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (!normalized.equals(config.getIssuer())) {
            throw new InvalidToken("issuer mismatch");
        }
    }

    private void validateAudience(Map<String, Object> claims) {
        Object audValue = claims.get("aud");
        boolean matched = false;
        if (audValue instanceof String aud) {
            matched = config.getClientId().equals(aud);
        } else if (audValue instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof String aud && config.getClientId().equals(aud)) {
                    matched = true;
                    break;
                }
            }
        }
        if (!matched) {
            throw new InvalidToken("audience mismatch");
        }
    }

    // ---------------------------------------------------------------------
    // Credential extraction and session check
    // ---------------------------------------------------------------------

    static String extractCookie(String cookieHeader, String cookieName) {
        if (cookieHeader == null || cookieHeader.isEmpty() || cookieName == null) {
            return null;
        }
        for (String segment : cookieHeader.split(";")) {
            String part = segment.trim();
            if (part.isEmpty()) {
                continue;
            }
            int eq = part.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String name = part.substring(0, eq).trim();
            if (!name.equals(cookieName)) {
                continue;
            }
            String value = part.substring(eq + 1).trim();
            if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length() - 1);
            }
            return value;
        }
        return null;
    }

    private static String extractBearer(String authorizationHeader) {
        if (authorizationHeader == null) {
            return null;
        }
        Matcher matcher = BEARER_PATTERN.matcher(authorizationHeader.trim());
        if (!matcher.matches()) {
            return null;
        }
        String token = matcher.group(1).trim();
        return token.isEmpty() ? null : token;
    }

    public AuthenticatedPrincipal authenticateCookieOrBearer(String cookieHeader, String authorizationHeader) {
        String sessionId = extractCookie(cookieHeader, config.getSessionCookieName());
        if (sessionId != null && !sessionId.isEmpty()) {
            Session session = authenticateSession(sessionId);
            if (session != null) {
                return new AuthenticatedPrincipal(
                        session.getSubject(),
                        session.getSid(),
                        session.getSessionId(),
                        session,
                        session.getClaims(),
                        "session");
            }
        }
        String bearer = extractBearer(authorizationHeader);
        if (bearer != null) {
            Map<String, Object> claims = verifyBearerToken(bearer);
            if (claims != null) {
                String subject = Json.asString(claims.get("sub"));
                String sid = Json.asString(claims.get("sid"));
                return new AuthenticatedPrincipal(subject, sid, null, null, claims, "bearer");
            }
        }
        return null;
    }

    public AuthenticatedPrincipal authenticateRequest(Request request) {
        if (request == null) {
            return null;
        }
        String authorization = request.getHeader("Authorization");
        if (authorization == null) {
            List<String> values = request.getHeaderValues("Authorization");
            if (!values.isEmpty()) {
                authorization = values.get(0);
            }
        }
        return authenticateCookieOrBearer(request.getCookieHeader(), authorization);
    }

    public HttpResponse handleSessionCheck(Map<String, ?> headers) {
        return handleSessionCheck("GET", headers);
    }

    public HttpResponse handleSessionCheck(String method, Map<String, ?> headers) {
        String cookieHeader = joinedHeader(headers, "Cookie", "; ");
        String authorization = firstHeader(headers, "Authorization");
        return sessionCheckResponse(method, cookieHeader, authorization);
    }

    public HttpResponse handleSessionCheck(Request request) {
        if (request == null) {
            return sessionCheckResponse("GET", null, null);
        }
        return sessionCheckResponse(request.getMethod(), request.getCookieHeader(),
                request.getHeader("Authorization"));
    }

    private HttpResponse sessionCheckResponse(String method, String cookieHeader, String authorization) {
        String normalizedMethod = method == null ? "" : method.toUpperCase(Locale.ROOT);
        if (!normalizedMethod.equals("GET") && !normalizedMethod.equals("POST")) {
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("error", "method_not_allowed");
            return HttpResponse.builder(405)
                    .header("Allow", "GET, POST")
                    .header("Content-Type", "application/json")
                    .header("Cache-Control", "no-store")
                    .body(Json.stringifyBytes(error))
                    .build();
        }
        AuthenticatedPrincipal principal;
        try {
            principal = authenticateCookieOrBearer(cookieHeader, authorization);
        } catch (RuntimeException e) {
            principal = null;
        }
        if (principal == null) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("authenticated", false);
            return HttpResponse.builder(401)
                    .header("Content-Type", "application/json")
                    .header("Cache-Control", "no-store")
                    .body(Json.stringifyBytes(body))
                    .build();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("authenticated", true);
        body.put("subject", principal.getSubject());
        body.put("sid", principal.getSid());
        body.put("session_id", principal.getSessionId());
        return HttpResponse.builder(200)
                .header("Content-Type", "application/json")
                .header("Cache-Control", "no-store")
                .body(Json.stringifyBytes(body))
                .build();
    }

    private static String firstHeader(Map<String, ?> headers, String name) {
        if (headers == null) {
            return null;
        }
        for (Map.Entry<String, ?> entry : headers.entrySet()) {
            if (entry.getKey() == null || !entry.getKey().equalsIgnoreCase(name)) {
                continue;
            }
            Object value = entry.getValue();
            if (value instanceof Iterable<?> iterable) {
                for (Object item : iterable) {
                    if (item != null) {
                        return String.valueOf(item);
                    }
                }
                return null;
            }
            if (value != null && value.getClass().isArray()) {
                int length = java.lang.reflect.Array.getLength(value);
                for (int i = 0; i < length; i++) {
                    Object item = java.lang.reflect.Array.get(value, i);
                    if (item != null) {
                        return String.valueOf(item);
                    }
                }
                return null;
            }
            return value == null ? null : String.valueOf(value);
        }
        return null;
    }

    private static String joinedHeader(Map<String, ?> headers, String name, String separator) {
        if (headers == null) {
            return null;
        }
        List<String> values = new ArrayList<>();
        for (Map.Entry<String, ?> entry : headers.entrySet()) {
            if (entry.getKey() == null || !entry.getKey().equalsIgnoreCase(name)) {
                continue;
            }
            Object value = entry.getValue();
            if (value instanceof Iterable<?> iterable) {
                for (Object item : iterable) {
                    if (item != null) {
                        values.add(String.valueOf(item));
                    }
                }
            } else if (value != null && value.getClass().isArray()) {
                int length = java.lang.reflect.Array.getLength(value);
                for (int i = 0; i < length; i++) {
                    Object item = java.lang.reflect.Array.get(value, i);
                    if (item != null) {
                        values.add(String.valueOf(item));
                    }
                }
            } else if (value != null) {
                values.add(String.valueOf(value));
            }
        }
        return values.isEmpty() ? null : String.join(separator, values);
    }

    // ---------------------------------------------------------------------
    // Logout token processing and HTTP endpoint
    // ---------------------------------------------------------------------

    public LogoutTokenOutcome processLogoutToken(String token) {
        return processLogoutToken(token, null);
    }

    public LogoutTokenOutcome processLogoutToken(String token, String jwksUriOverride) {
        if (token == null || token.trim().isEmpty()) {
            throw new InvalidToken("missing logout token");
        }
        JwtCodec.DecodedJwt jwt = JwtCodec.decode(token.trim());
        if (!"RS256".equals(jwt.headerString("alg"))) {
            throw new InvalidToken("unsupported jwt algorithm");
        }
        if (!"logout+jwt".equals(jwt.headerString("typ"))) {
            throw new InvalidToken("invalid logout token typ");
        }
        String jwksUri = resolveLogoutJwksUri(jwksUriOverride);
        jwksClient.verify(jwt, jwksUri);
        Map<String, Object> claims = jwt.payload();

        validateIssuer(claims);
        validateAudience(claims);
        Object iatValue = claims.get("iat");
        if (!(iatValue instanceof Number) || Json.asDouble(iatValue) == null) {
            throw new InvalidToken("missing or invalid iat");
        }
        double iat = Json.asDouble(iatValue);
        double now = (double) now();
        double skew = (double) config.getClockSkewSeconds();
        if (iat > now + skew) {
            throw new InvalidToken("iat in future");
        }
        if (claims.containsKey("exp")) {
            Object expValue = claims.get("exp");
            if (!(expValue instanceof Number) || Json.asDouble(expValue) == null) {
                throw new InvalidToken("invalid exp");
            }
            double exp = Json.asDouble(expValue);
            if (!(now - skew < exp)) {
                throw new InvalidToken("token expired");
            }
        }
        Object jtiValue = claims.get("jti");
        if (!(jtiValue instanceof String jti) || jti.trim().isEmpty()) {
            throw new InvalidToken("missing jti");
        }
        if (claims.containsKey("nonce")) {
            throw new InvalidToken("nonce not allowed");
        }
        Object eventsValue = claims.get("events");
        if (!(eventsValue instanceof Map<?, ?> events)) {
            throw new InvalidToken("missing events");
        }
        Object logoutEvent = events.get(BACKCHANNEL_LOGOUT_EVENT);
        if (!(logoutEvent instanceof Map<?, ?>)) {
            throw new InvalidToken("invalid events");
        }
        String subject = null;
        if (claims.containsKey("sub")) {
            Object subValue = claims.get("sub");
            if (!(subValue instanceof String subString)) {
                throw new InvalidToken("invalid sub");
            }
            if (!subString.trim().isEmpty()) {
                subject = subString;
            }
        }
        String sid = null;
        if (claims.containsKey("sid")) {
            Object sidValue = claims.get("sid");
            if (!(sidValue instanceof String sidString)) {
                throw new InvalidToken("invalid sid");
            }
            if (!sidString.trim().isEmpty()) {
                sid = sidString;
            }
        }
        if (subject == null && sid == null) {
            throw new InvalidToken("missing sub or sid");
        }
        boolean isTestChallenge = Boolean.TRUE.equals(claims.get("brainid_test"))
                || "brainid:slo-verification".equals(subject);
        if (isTestChallenge) {
            return LogoutTokenOutcome.testChallenge(computeTestProof(jti));
        }
        boolean fresh;
        try {
            fresh = revocationStore.markJtiSeen(jti, config.getRevocationTtlSeconds());
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("revocation store failure", e);
        }
        if (!fresh) {
            return LogoutTokenOutcome.duplicate();
        }
        try {
            if (sid != null) {
                int deleted = sessionStore.deleteBySid(sid);
                revocationStore.markRevokedSid(sid, config.getRevocationTtlSeconds());
                // A sid that matches no local session means the protocol did not bind local
                // sessions to the central sid (CAS/JWT/Form): fall back to the subject.
                if (deleted == 0 && subject != null) {
                    deleted += sessionStore.deleteBySubject(subject);
                    revocationStore.markRevokedSubject(
                            subject, config.getRevocationTtlSeconds());
                }
                return LogoutTokenOutcome.ok(deleted);
            }
            int deleted = sessionStore.deleteBySubject(subject);
            revocationStore.markRevokedSubject(subject, config.getRevocationTtlSeconds());
            return LogoutTokenOutcome.ok(deleted);
        } catch (StorageError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new StorageError("storage failure while processing logout", e);
        }
    }

    private String resolveLogoutJwksUri(String override) {
        if (config.hasExplicitLogoutJwksUri()) {
            return config.getLogoutJwksUri();
        }
        if (override != null && !override.trim().isEmpty()) {
            String candidate = override.trim();
            try {
                URI uri = new URI(candidate);
                String scheme = uri.getScheme();
                String host = uri.getHost();
                if (!uri.isAbsolute() || scheme == null
                        || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                        || host == null || host.isEmpty()
                        || uri.getRawUserInfo() != null
                        || (scheme.equalsIgnoreCase("http") && !isLoopbackHost(host))) {
                    throw new InvalidRequest("invalid jwks_uri");
                }
            } catch (URISyntaxException e) {
                throw new InvalidRequest("invalid jwks_uri");
            }
            return candidate;
        }
        return config.getLogoutJwksUri();
    }

    private static boolean isLoopbackHost(String host) {
        String normalized = host.trim();
        if (normalized.startsWith("[")) {
            normalized = normalized.substring(1);
        }
        if (normalized.endsWith("]")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        normalized = normalized.toLowerCase(Locale.ROOT);
        return normalized.equals("localhost")
                || normalized.equals("127.0.0.1")
                || normalized.equals("::1")
                || normalized.endsWith(".localhost");
    }

    public String computeTestProof(String jti) {
        return computeTestProof(jti, config.getClientSecret());
    }

    public static String computeTestProof(String jti, String clientSecret) {
        if (jti == null || clientSecret == null) {
            throw new IllegalArgumentException("jti and clientSecret are required");
        }
        return Crypto.hmacSha256Hex(clientSecret, jti);
    }

    public boolean verifyTestProof(String proof, String jti) {
        return verifyTestProof(proof, jti, config.getClientSecret());
    }

    public static boolean verifyTestProof(String proof, String jti, String clientSecret) {
        if (proof == null || jti == null || clientSecret == null) {
            return false;
        }
        String expected = computeTestProof(jti, clientSecret);
        return Crypto.constantTimeEquals(expected, proof);
    }

    public HttpResponse handleLogoutNotification(Request request) {
        if (request == null) {
            return logoutNotificationError(400, "invalid_request", "missing request");
        }
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("error", "method_not_allowed");
            return HttpResponse.builder(405)
                    .header("Allow", "POST")
                    .header("Content-Type", "application/json")
                    .header("Cache-Control", "no-store")
                    .body(Json.stringifyBytes(body))
                    .build();
        }
        byte[] rawBody = request.getBody();
        if (rawBody.length > MAX_LOGOUT_BODY_BYTES) {
            return logoutNotificationError(400, "invalid_request", "body too large");
        }
        String token;
        try {
            token = extractLogoutToken(request, rawBody);
        } catch (InvalidRequest e) {
            return logoutNotificationError(400, "invalid_request", safeReason(e));
        }
        try {
            LogoutTokenOutcome outcome = processLogoutToken(token, null);
            if (outcome.isTest()) {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("proof", outcome.getProof());
                body.put("test", true);
                return jsonWithNoStore(200, body);
            }
            if (outcome.isDuplicate()) {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("ok", true);
                body.put("duplicate", true);
                return jsonWithNoStore(200, body);
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("ok", true);
            return jsonWithNoStore(200, body);
        } catch (InvalidToken | InvalidRequest e) {
            return logoutNotificationError(400, "invalid_request", safeReason(e));
        } catch (ServerError | StorageError e) {
            return logoutNotificationError(500, "server_error", safeReason(e));
        } catch (RuntimeException e) {
            return logoutNotificationError(500, "server_error", "internal error");
        }
    }

    public HttpResponse handleLogoutNotification(String method, String contentType,
                                                 Map<String, String> query, byte[] body) {
        Request.Builder builder = Request.builder()
                .method(method)
                .contentType(contentType)
                .query(query)
                .body(body);
        return handleLogoutNotification(builder.build());
    }

    public HttpResponse handleLogoutNotification(String contentType, Map<String, String> query, byte[] body) {
        return handleLogoutNotification("POST", contentType, query, body);
    }

    private String extractLogoutToken(Request request, byte[] rawBody) {
        String contentType = request.getContentType();
        String baseType = "";
        if (contentType != null) {
            int semicolon = contentType.indexOf(';');
            baseType = (semicolon >= 0 ? contentType.substring(0, semicolon) : contentType)
                    .trim().toLowerCase(Locale.ROOT);
        }
        String bodyText = new String(rawBody, StandardCharsets.UTF_8);
        if ("application/jwt".equals(baseType)) {
            String token = bodyText.trim();
            if (token.isEmpty()) {
                throw new InvalidRequest("empty logout token");
            }
            return token;
        }
        if ("application/x-www-form-urlencoded".equals(baseType)) {
            Map<String, String> form;
            try {
                form = UrlCodec.parseForm(bodyText);
            } catch (IllegalArgumentException e) {
                throw new InvalidRequest("invalid form body");
            }
            String token = form.get("logout_token");
            if (token == null || token.isEmpty()) {
                token = request.getQueryParam("logout_token");
            }
            if (token == null || token.isEmpty()) {
                throw new InvalidRequest("missing logout_token");
            }
            return token;
        }
        if ("application/json".equals(baseType)) {
            Map<String, Object> json;
            try {
                json = Json.asObject(Json.parse(bodyText));
            } catch (RuntimeException e) {
                json = null;
            }
            if (json == null) {
                throw new InvalidRequest("invalid json body");
            }
            Object tokenValue = json.get("logout_token");
            if (!(tokenValue instanceof String token) || token.isEmpty()) {
                throw new InvalidRequest("missing logout_token");
            }
            return token;
        }
        String token = null;
        try {
            Map<String, String> form = UrlCodec.parseForm(bodyText);
            token = form.get("logout_token");
        } catch (IllegalArgumentException ignored) {
            // Fall through to query parameter.
        }
        if (token == null || token.isEmpty()) {
            token = request.getQueryParam("logout_token");
        }
        if (token == null || token.isEmpty()) {
            throw new InvalidRequest("missing logout_token");
        }
        return token;
    }

    private HttpResponse logoutNotificationError(int status, String error, String description) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", error);
        body.put("error_description", description == null ? error : description);
        return jsonWithNoStore(status, body);
    }

    private static HttpResponse jsonWithNoStore(int status, Object body) {
        return HttpResponse.builder(status)
                .header("Content-Type", "application/json")
                .header("Cache-Control", "no-store")
                .body(Json.stringifyBytes(body))
                .build();
    }

    private static String safeReason(Throwable throwable) {
        String message = throwable == null ? null : throwable.getMessage();
        if (message == null || message.isEmpty()) {
            return "request failed";
        }
        return message;
    }

    // ---------------------------------------------------------------------
    // Local logout
    // ---------------------------------------------------------------------

    public HttpResponse handleLocalLogout(Request request) {
        String cookieHeader = request == null ? null : request.getCookieHeader();
        String sessionId = extractCookie(cookieHeader, config.getSessionCookieName());
        return handleLocalLogout(sessionId);
    }

    public HttpResponse handleLocalLogout(String sessionId) {
        Session session = null;
        if (sessionId != null && !sessionId.isEmpty()) {
            try {
                session = sessionStore.findById(sessionId);
                sessionStore.deleteById(sessionId);
            } catch (StorageError e) {
                throw e;
            } catch (RuntimeException e) {
                throw new StorageError("session store failure", e);
            }
            if (session != null) {
                try {
                    if (session.getSid() != null && !session.getSid().isEmpty()) {
                        revocationStore.markRevokedSid(session.getSid(), config.getRevocationTtlSeconds());
                    }
                    if (session.getSubject() != null && !session.getSubject().isEmpty()) {
                        revocationStore.markRevokedSubject(session.getSubject(), config.getRevocationTtlSeconds());
                    }
                } catch (StorageError e) {
                    throw e;
                } catch (RuntimeException e) {
                    throw new StorageError("revocation store failure", e);
                }
            }
        }
        String idToken = session == null ? null : session.getIdToken();
        String location = logoutRedirectUrl(idToken);
        String cookie = config.getSessionCookieName() + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax"
                + (config.isCookieSecure() ? "; Secure" : "");
        return HttpResponse.builder(302)
                .header("Location", location)
                .header("Cache-Control", "no-store")
                .header("Set-Cookie", cookie)
                .build();
    }

    /** Set-Cookie header for the browser-bound pending login state cookie. */
    public String stateCookieHeader(String state) {
        return config.getLoginStateCookieName() + "=" + state + "; Path=/; Max-Age="
                + config.getPendingLoginTtlSeconds() + "; HttpOnly; SameSite=Lax"
                + (config.isCookieSecure() ? "; Secure" : "");
    }

    /** Set-Cookie header clearing the pending login state cookie. */
    public String clearStateCookieHeader() {
        return config.getLoginStateCookieName()
                + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax"
                + (config.isCookieSecure() ? "; Secure" : "");
    }

    public String logoutRedirectUrl(String idToken) {
        String base = config.getEndSessionEndpoint();
        if (config.getProtocol() != cn.tolim.brainid.oapi.sdk.config.ProtocolType.OIDC
                || idToken == null || idToken.isEmpty()) {
            return base;
        }
        Map<String, String> params = new LinkedHashMap<>();
        params.put("id_token_hint", idToken);
        params.put("client_id", config.getClientId());
        params.put("post_logout_redirect_uri", config.getPostLogoutRedirectUri());
        params.put("state", Crypto.randomUrlSafeString(32));
        return base + "?" + UrlCodec.buildQuery(params);
    }

    // ---------------------------------------------------------------------
    // RabbitMQ message pure handler
    // ---------------------------------------------------------------------

    public LogoutOutcome handleLogoutMessage(String payload) {
        if (payload == null || payload.trim().isEmpty()) {
            return LogoutOutcome.invalidMessage("invalid message json");
        }
        Map<String, Object> message;
        try {
            message = Json.asObject(Json.parse(payload));
        } catch (RuntimeException e) {
            message = null;
        }
        if (message == null) {
            return LogoutOutcome.invalidMessage("invalid message json");
        }
        Object tokenValue = message.get("token");
        if (!(tokenValue instanceof String token) || token.isEmpty()) {
            return LogoutOutcome.invalidMessage("missing token");
        }
        Object clientIdValue = message.get("clientId");
        if (!(clientIdValue instanceof String clientId) || !config.getClientId().equals(clientId)) {
            return LogoutOutcome.ignored("client_id_mismatch");
        }
        String configuredAppId = config.getAppId();
        Object appIdValue = message.get("appId");
        if (!configuredAppId.isEmpty() && appIdValue != null && !configuredAppId.equals(appIdValue)) {
            return LogoutOutcome.ignored("app_id_mismatch");
        }
        String jwksOverride = null;
        Object jwksValue = message.get("jwksUri");
        if (jwksValue != null) {
            if (!(jwksValue instanceof String jwksString)) {
                return LogoutOutcome.invalidMessage("invalid jwksUri");
            }
            if (!jwksString.trim().isEmpty()) {
                jwksOverride = jwksString.trim();
            }
        }
        try {
            LogoutTokenOutcome tokenOutcome = processLogoutToken(token, jwksOverride);
            return LogoutOutcome.fromTokenOutcome(tokenOutcome);
        } catch (InvalidToken e) {
            return LogoutOutcome.invalidToken(safeReason(e));
        } catch (InvalidRequest e) {
            return LogoutOutcome.invalidMessage(safeReason(e));
        } catch (ServerError e) {
            return LogoutOutcome.serverError(safeReason(e));
        } catch (StorageError e) {
            return LogoutOutcome.serverError("storage failure");
        } catch (RuntimeException e) {
            return LogoutOutcome.serverError("message processing failed");
        }
    }

    // ---------------------------------------------------------------------
    // Framework adapter route dispatch
    // ---------------------------------------------------------------------

    /**
     * Dispatches one of the configured protocol routes.
     *
     * @return the response, or {@code null} when the path is not an SDK route
     */
    public HttpResponse handleRoute(Request request) {
        if (request == null) {
            return null;
        }
        String path = request.getPath();
        if (path == null) {
            path = "";
        }
        String method = request.getMethod() == null ? "" : request.getMethod().toUpperCase(Locale.ROOT);
        if (path.equals(config.getLoginPath())) {
            if (!method.equals("GET")) {
                return methodNotAllowed("GET");
            }
            try {
                LoginStartResult start = startLogin(request.getQueryParam("redirect_after"));
                return HttpResponse.builder(302)
                        .header("Location", start.getUrl())
                        .header("Set-Cookie", stateCookieHeader(start.getState()))
                        .header("Cache-Control", "no-store")
                        .build();
            } catch (RuntimeException e) {
                return logoutNotificationError(500, "server_error", "login start failed");
            }
        }
        if (path.equals(config.getCallbackPath())) {
            if (!method.equals("GET") && !method.equals("POST")) {
                return methodNotAllowed("GET, POST");
            }
            return handleCallbackRoute(request);
        }
        if (path.equals(config.getLogoutNotificationPath())) {
            return handleLogoutNotification(request);
        }
        if (path.equals(config.getLogoutPath())) {
            if (!method.equals("GET") && !method.equals("POST")) {
                return methodNotAllowed("GET, POST");
            }
            try {
                return handleLocalLogout(request);
            } catch (BaseException e) {
                return logoutNotificationError(500, "server_error", safeReason(e));
            } catch (RuntimeException e) {
                return logoutNotificationError(500, "server_error", "local logout failed");
            }
        }
        if (path.equals(config.getSessionCheckPath())) {
            return handleSessionCheck(request);
        }
        return null;
    }

    public HttpResponse dispatch(Request request) {
        return handleRoute(request);
    }

    private HttpResponse handleCallbackRoute(Request request) {
        try {
            Map<String, String> params = new LinkedHashMap<>(request.getQuery());
            if ("POST".equalsIgnoreCase(request.getMethod())) {
                byte[] body = request.getBody();
                if (body.length > 0) {
                    String baseType = ProtocolSupport.baseContentType(request.getContentType());
                    if (baseType.isEmpty() || "application/x-www-form-urlencoded".equals(baseType)) {
                        try {
                            params.putAll(UrlCodec.parseForm(request.getBodyText()));
                        } catch (IllegalArgumentException e) {
                            return callbackError("invalid form body");
                        }
                    }
                }
            }
            String loginStateCookie = extractCookie(
                    request.getCookieHeader(), config.getLoginStateCookieName());
            AuthResult result = handleCallback(params, loginStateCookie);
            Session session = result.getSession();
            String cookie = config.getSessionCookieName() + "=" + session.getSessionId()
                    + "; Path=/; Max-Age=" + config.getSessionTtlSeconds()
                    + "; HttpOnly; SameSite=Lax"
                    + (config.isCookieSecure() ? "; Secure" : "");
            return HttpResponse.builder(302)
                    .header("Location", result.getRedirectAfter())
                    .header("Set-Cookie", cookie)
                    .header("Set-Cookie", clearStateCookieHeader())
                    .header("Cache-Control", "no-store")
                    .build();
        } catch (ServerError | StorageError e) {
            return callbackServerError(safeReason(e));
        } catch (BaseException e) {
            return callbackError(safeReason(e));
        } catch (RuntimeException e) {
            return callbackError("callback failed");
        }
    }

    private HttpResponse callbackError(String description) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "invalid_request");
        body.put("error_description", description);
        return jsonWithNoStore(400, body);
    }

    private HttpResponse callbackServerError(String description) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "server_error");
        body.put("error_description", description);
        return jsonWithNoStore(500, body);
    }

    private HttpResponse methodNotAllowed(String allow) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "method_not_allowed");
        return HttpResponse.builder(405)
                .header("Allow", allow)
                .header("Content-Type", "application/json")
                .header("Cache-Control", "no-store")
                .body(Json.stringifyBytes(body))
                .build();
    }

    /** Fluent builder for {@link Auth}. */
    public static final class Builder {
        private final Config config;
        private SessionStore sessionStore;
        private RevocationStore revocationStore;
        private PendingLoginStore pendingLoginStore;
        private Clock clock = Clock.systemUTC();

        private Builder(Config config) {
            this.config = config;
        }

        public Builder sessionStore(SessionStore sessionStore) {
            this.sessionStore = sessionStore;
            return this;
        }

        public Builder revocationStore(RevocationStore revocationStore) {
            this.revocationStore = revocationStore;
            return this;
        }

        public Builder pendingLoginStore(PendingLoginStore pendingLoginStore) {
            this.pendingLoginStore = pendingLoginStore;
            return this;
        }

        public Builder clock(Clock clock) {
            this.clock = clock == null ? Clock.systemUTC() : clock;
            return this;
        }

        public Auth build() {
            SessionStore sessions = sessionStore == null ? new InMemorySessionStore() : sessionStore;
            RevocationStore revocations = revocationStore == null
                    ? new InMemoryRevocationStore(clock) : revocationStore;
            PendingLoginStore pendingLogins = pendingLoginStore == null
                    ? new InMemoryPendingLoginStore(clock) : pendingLoginStore;
            return new Auth(config, sessions, revocations, pendingLogins, clock);
        }
    }
}
