package cn.tolim.brainid.platform.sdk.client;

import cn.tolim.brainid.platform.sdk.oidc.OidcClientAuthentication;
import cn.tolim.brainid.platform.sdk.oidc.Pkce;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcAuthorizationRequest;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcConfiguration;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcIdToken;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcTokenSet;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcUserInfo;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrainIdOidcClientTest {

    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> query = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>("");
    private final AtomicInteger tokenStatus = new AtomicInteger(200);
    private final AtomicReference<String> tokenBody = new AtomicReference<>("{}");
    private final AtomicInteger userInfoStatus = new AtomicInteger(200);
    private final AtomicReference<String> userInfoBody = new AtomicReference<>("{}");
    private final AtomicReference<String> userInfoContentType =
            new AtomicReference<>("application/json");
    private final AtomicInteger revocationStatus = new AtomicInteger(200);
    private final AtomicReference<String> revocationBody = new AtomicReference<>("{}");

    private HttpServer server;
    private RSAKey signingKey;
    private String issuer;
    private URI discoveryUri;
    private OidcConfiguration configuration;

    @BeforeEach
    void startServer() throws Exception {
        signingKey = new RSAKeyGenerator(2048).keyID("kid-1").generate();
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::handle);
        server.start();
        issuer = "http://localhost:" + server.getAddress().getPort();
        discoveryUri = URI.create(issuer + "/discovery");
        configuration = BrainIdOidcClient.discover(discoveryUri, "client-1");
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void discoveryLoadsConfigurationWithClientId() {
        assertThat(configuration.issuer().toString()).isEqualTo(issuer);
        assertThat(configuration.authorizationEndpoint().toString())
                .isEqualTo(issuer + "/authorize");
        assertThat(configuration.tokenEndpoint().toString())
                .isEqualTo(issuer + "/token");
        assertThat(configuration.userinfoEndpoint().toString())
                .isEqualTo(issuer + "/userinfo");
        assertThat(configuration.jwksUri().toString()).isEqualTo(issuer + "/jwks");
        assertThat(configuration.endSessionEndpoint().toString())
                .isEqualTo(issuer + "/end-session");
        assertThat(configuration.revocationEndpoint().toString())
                .isEqualTo(issuer + "/revoke");
        assertThat(configuration.scopesSupported()).contains("openid", "profile");
        assertThat(configuration.idTokenSigningAlgValuesSupported()).contains("RS256");
        assertThat(configuration.codeChallengeMethodsSupported()).contains("S256");
        assertThat(query.get()).contains("client_id=client-1");
    }

    @Test
    void authorizationUrlContainsStateNoncePkceAndScopes() {
        String verifier = Pkce.generateCodeVerifier();
        OidcAuthorizationRequest request = OidcAuthorizationRequest
                .builder(URI.create("https://app.example/callback"))
                .state("state-1")
                .nonce("nonce-1")
                .codeVerifier(verifier)
                .scopes("openid", "profile")
                .prompt("login")
                .loginHint("zhangsan")
                .maxAge(0)
                .build();

        String url = client().authorizationUrl(request);

        assertThat(request.toString())
                .contains("codeVerifier=***")
                .doesNotContain(verifier);
        assertThat(url)
                .startsWith(issuer + "/authorize?")
                .contains("response_type=code")
                .contains("client_id=client-1")
                .contains("state=state-1")
                .contains("nonce=nonce-1")
                .contains("scope=openid%20profile")
                .contains("redirect_uri=https%3A%2F%2Fapp.example%2Fcallback")
                .contains("code_challenge_method=S256")
                .contains("code_challenge=" + Pkce.codeChallengeS256(verifier))
                .contains("prompt=login")
                .contains("login_hint=zhangsan")
                .contains("max_age=0");
    }

    @Test
    void publicClientRequiresPkce() {
        BrainIdOidcClient publicClient = BrainIdOidcClient.builder(configuration)
                .clientId("client-1")
                .build();
        OidcAuthorizationRequest request = OidcAuthorizationRequest
                .builder(URI.create("https://app.example/callback"))
                .state("state-1")
                .build();

        assertThatThrownBy(() -> publicClient.authorizationUrl(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("codeVerifier");

        assertThatThrownBy(() -> publicClient.exchangeCode(
                "code-1", null, URI.create("https://app.example/callback")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("codeVerifier");
    }

    @Test
    void exchangeCodeUsesBasicAuthenticationAndParsesTokens() {
        tokenBody.set("""
                {
                  "access_token": "access-1",
                  "token_type": "bearer",
                  "expires_in": 1800,
                  "refresh_token": "refresh-1",
                  "scope": "openid profile",
                  "id_token": "id-token-1"
                }
                """);
        String verifier = Pkce.generateCodeVerifier();

        OidcTokenSet tokens = client().exchangeCode(
                "code-1", verifier, URI.create("https://app.example/callback"));

        assertThat(tokens.accessToken()).isEqualTo("access-1");
        assertThat(tokens.tokenType()).isEqualTo("bearer");
        assertThat(tokens.refreshToken()).isEqualTo("refresh-1");
        assertThat(tokens.idToken()).isEqualTo("id-token-1");
        assertThat(tokens.scope()).isEqualTo("openid profile");
        assertThat(tokens.expiresIn()).isEqualTo(1800);
        assertThat(tokens.expiresAt()).isNotNull();
        assertThat(tokens.authorizationHeader()).isEqualTo("bearer access-1");
        assertThat(tokens.toString())
                .contains("accessToken=***", "refreshToken=***", "idToken=***")
                .doesNotContain("access-1", "refresh-1", "id-token-1");
        assertThat(method.get()).isEqualTo("POST");
        assertThat(path.get()).isEqualTo("/token");
        assertThat(contentType.get()).startsWith("application/x-www-form-urlencoded");
        assertThat(requestBody.get())
                .contains("grant_type=authorization_code")
                .contains("code=code-1")
                .contains("code_verifier=" + verifier)
                .contains("redirect_uri=https%3A%2F%2Fapp.example%2Fcallback");
        assertThat(decodeBasic(authorization.get()))
                .isEqualTo("client-1:secret-1");
    }

    @Test
    void exchangeCodeForPublicClientUsesClientIdAndPkce() {
        tokenBody.set("""
                {
                  "access_token": "access-1",
                  "token_type": "Bearer",
                  "expires_in": 300
                }
                """);
        BrainIdOidcClient publicClient = BrainIdOidcClient.builder(configuration)
                .clientId("client-1")
                .build();
        String verifier = Pkce.generateCodeVerifier();

        publicClient.exchangeCode(
                "code-1", verifier, URI.create("https://app.example/callback"));

        assertThat(authorization.get()).isNull();
        assertThat(requestBody.get())
                .contains("client_id=client-1")
                .contains("code_verifier=" + verifier);
    }

    @Test
    void exchangeCodeSupportsClientSecretPost() {
        tokenBody.set("""
                {
                  "access_token": "access-1",
                  "token_type": "Bearer"
                }
                """);
        BrainIdOidcClient postClient = BrainIdOidcClient.builder(configuration)
                .clientId("client-1")
                .clientSecret("secret-1")
                .authentication(OidcClientAuthentication.CLIENT_SECRET_POST)
                .build();

        postClient.exchangeCode(
                "code-1", null, URI.create("https://app.example/callback"));

        assertThat(authorization.get()).isNull();
        assertThat(requestBody.get())
                .contains("client_id=client-1")
                .contains("client_secret=secret-1");
    }

    @Test
    void refreshUsesRefreshTokenGrant() {
        tokenBody.set("""
                {
                  "access_token": "access-2",
                  "token_type": "Bearer",
                  "expires_in": 1800
                }
                """);

        OidcTokenSet tokens = client().refresh(
                "refresh-1", List.of("openid", "profile"));

        assertThat(tokens.accessToken()).isEqualTo("access-2");
        assertThat(requestBody.get())
                .contains("grant_type=refresh_token")
                .contains("refresh_token=refresh-1")
                .contains("scope=openid+profile");
    }

    @Test
    void tokenEndpointOauthErrorWithHttp200IsRejected() {
        tokenBody.set("""
                {
                  "error": "invalid_grant",
                  "error_description": "authorization code is invalid"
                }
                """);

        assertThatThrownBy(() -> client().exchangeCode(
                "code-1", null, URI.create("https://app.example/callback")))
                .isInstanceOfSatisfying(BrainIdOidcException.class, exception -> {
                    assertThat(exception.statusCode()).isEqualTo(200);
                    assertThat(exception.error()).isEqualTo("invalid_grant");
                    assertThat(exception.description())
                            .isEqualTo("authorization code is invalid");
                    assertThat(exception.isInvalidGrant()).isTrue();
                });
    }

    @Test
    void tokenEndpointHttpErrorIsRejected() {
        tokenStatus.set(401);
        tokenBody.set("""
                {
                  "error": "invalid_client",
                  "error_description": "client authentication failed"
                }
                """);

        assertThatThrownBy(() -> client().exchangeCode(
                "code-1", null, URI.create("https://app.example/callback")))
                .isInstanceOfSatisfying(BrainIdOidcException.class, exception -> {
                    assertThat(exception.statusCode()).isEqualTo(401);
                    assertThat(exception.error()).isEqualTo("invalid_client");
                    assertThat(exception.isUnauthorized()).isTrue();
                });
    }

    @Test
    void userInfoParsesJsonClaims() {
        userInfoBody.set("""
                {
                  "sub": "u-1",
                  "userId": "u-1",
                  "user": "zhangsan",
                  "displayName": "Zhang San",
                  "email": "zhangsan@example.com",
                  "departmentId": "d-1",
                  "institution": "inst-1",
                  "online_ticket": "session-1"
                }
                """);

        OidcUserInfo userInfo = client().userInfo("access-1");

        assertThat(userInfo.subject()).isEqualTo("u-1");
        assertThat(userInfo.userId()).isEqualTo("u-1");
        assertThat(userInfo.username()).isEqualTo("zhangsan");
        assertThat(userInfo.displayName()).isEqualTo("Zhang San");
        assertThat(userInfo.email()).isEqualTo("zhangsan@example.com");
        assertThat(userInfo.departmentId()).isEqualTo("d-1");
        assertThat(userInfo.institution()).isEqualTo("inst-1");
        assertThat(userInfo.sessionId()).isEqualTo("session-1");
        assertThat(method.get()).isEqualTo("GET");
        assertThat(path.get()).isEqualTo("/userinfo");
        assertThat(authorization.get()).isEqualTo("Bearer access-1");
    }

    @Test
    void userInfoVerifiesSignedJwt() throws Exception {
        userInfoContentType.set("application/jwt");
        userInfoBody.set(signedUserInfo());

        OidcUserInfo userInfo = client().userInfo("access-1");

        assertThat(userInfo.subject()).isEqualTo("u-1");
        assertThat(userInfo.userId()).isEqualTo("u-1");
        assertThat(userInfo.sessionId()).isEqualTo("session-1");
    }

    @Test
    void idTokenIsVerifiedWithJwks() throws Exception {
        String nonce = "nonce-1";
        String idToken = idToken(nonce, "client-1", Instant.now().plusSeconds(300));

        OidcIdToken claims = client().verifyIdToken(idToken, nonce);

        assertThat(claims.subject()).isEqualTo("u-1");
        assertThat(claims.issuer()).isEqualTo(issuer);
        assertThat(claims.audience()).containsExactly("client-1");
        assertThat(claims.nonce()).isEqualTo(nonce);
        assertThat(claims.expiration()).isAfter(Instant.now());
    }

    @Test
    void idTokenWithWrongNonceIsRejected() throws Exception {
        String idToken = idToken(
                "other-nonce", "client-1", Instant.now().plusSeconds(300));

        assertThatThrownBy(() -> client().verifyIdToken(idToken, "nonce-1"))
                .isInstanceOfSatisfying(BrainIdOidcException.class, exception -> {
                    assertThat(exception.isProtocolFailure()).isTrue();
                    assertThat(exception.getMessage()).contains("nonce");
                });
    }

    @Test
    void idTokenWithWrongAudienceIsRejected() throws Exception {
        String idToken = idToken(
                "nonce-1", "other-client", Instant.now().plusSeconds(300));

        assertThatThrownBy(() -> client().verifyIdToken(idToken, "nonce-1"))
                .isInstanceOfSatisfying(BrainIdOidcException.class, exception -> {
                    assertThat(exception.isProtocolFailure()).isTrue();
                    assertThat(exception.getMessage()).contains("audience");
                });
    }

    @Test
    void expiredIdTokenIsRejected() throws Exception {
        String idToken = idToken(
                "nonce-1", "client-1", Instant.now().minusSeconds(300));

        assertThatThrownBy(() -> client().verifyIdToken(idToken, "nonce-1"))
                .isInstanceOfSatisfying(BrainIdOidcException.class, exception -> {
                    assertThat(exception.isProtocolFailure()).isTrue();
                    assertThat(exception.getMessage()).contains("expired");
                });
    }

    @Test
    void revokeUsesClientAuthentication() {
        client().revoke("refresh-1", "refresh_token");

        assertThat(method.get()).isEqualTo("POST");
        assertThat(path.get()).isEqualTo("/revoke");
        assertThat(decodeBasic(authorization.get())).isEqualTo("client-1:secret-1");
        assertThat(requestBody.get())
                .contains("token=refresh-1")
                .contains("token_type_hint=refresh_token");
    }

    @Test
    void endSessionUrlContainsLogoutParameters() {
        URI url = client().endSessionUrl(
                "id-token-1",
                URI.create("https://app.example/logout"),
                "state-1");

        assertThat(url.toString())
                .startsWith(issuer + "/end-session?")
                .contains("id_token_hint=id-token-1")
                .contains("post_logout_redirect_uri=https%3A%2F%2Fapp.example%2Flogout")
                .contains("state=state-1");
    }

    private BrainIdOidcClient client() {
        return BrainIdOidcClient.builder(configuration)
                .clientId("client-1")
                .clientSecret("secret-1")
                .build();
    }

    private String signedUserInfo() throws JOSEException {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject("u-1")
                .audience("client-1")
                .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .issueTime(new Date())
                .claim("userId", "u-1")
                .claim("online_ticket", "session-1")
                .build();
        return sign(claims);
    }

    private String idToken(String nonce, String audience, Instant expiration)
            throws JOSEException {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("u-1")
                .audience(audience)
                .expirationTime(Date.from(expiration))
                .issueTime(new Date())
                .claim("nonce", nonce)
                .build();
        return sign(claims);
    }

    private String sign(JWTClaimsSet claims) throws JOSEException {
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(signingKey.getKeyID())
                        .build(),
                claims);
        jwt.sign(new RSASSASigner(signingKey));
        return jwt.serialize();
    }

    private static String decodeBasic(String header) {
        assertThat(header).startsWith("Basic ");
        return new String(
                Base64.getDecoder().decode(header.substring(6)),
                StandardCharsets.UTF_8);
    }

    private void handle(HttpExchange exchange) throws IOException {
        method.set(exchange.getRequestMethod());
        path.set(exchange.getRequestURI().getPath());
        query.set(exchange.getRequestURI().getQuery());
        authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
        contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
        requestBody.set(new String(
                exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

        switch (path.get()) {
            case "/discovery" -> respond(exchange, 200, discoveryJson(), "application/json");
            case "/jwks" -> respond(
                    exchange,
                    200,
                    new JWKSet(signingKey.toPublicJWK()).toString(),
                    "application/json");
            case "/token" -> respond(
                    exchange, tokenStatus.get(), tokenBody.get(), "application/json");
            case "/userinfo" -> respond(
                    exchange,
                    userInfoStatus.get(),
                    userInfoBody.get(),
                    userInfoContentType.get());
            case "/revoke" -> respond(
                    exchange,
                    revocationStatus.get(),
                    revocationBody.get(),
                    "application/json");
            default -> respond(exchange, 404, "{}", "application/json");
        }
    }

    private String discoveryJson() {
        return """
                {
                  "issuer": "%s",
                  "authorization_endpoint": "%s/authorize",
                  "token_endpoint": "%s/token",
                  "userinfo_endpoint": "%s/userinfo",
                  "jwks_uri": "%s/jwks",
                  "end_session_endpoint": "%s/end-session",
                  "revocation_endpoint": "%s/revoke",
                  "scopes_supported": ["openid", "profile", "email"],
                  "grant_types_supported": ["authorization_code", "refresh_token"],
                  "response_types_supported": ["code"],
                  "token_endpoint_auth_methods_supported": [
                    "client_secret_basic",
                    "client_secret_post"
                  ],
                  "id_token_signing_alg_values_supported": ["RS256"],
                  "code_challenge_methods_supported": ["S256"]
                }
                """.formatted(
                issuer, issuer, issuer, issuer, issuer, issuer, issuer);
    }

    private static void respond(
            HttpExchange exchange, int status, String body, String contentType)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
