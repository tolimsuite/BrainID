package cn.tolim.brainid.platform.sdk.servlet;

import cn.tolim.brainid.platform.sdk.client.BrainIdOidcException;
import cn.tolim.brainid.platform.sdk.client.BrainIdOidcOperations;
import cn.tolim.brainid.platform.sdk.client.BrainIdPdpException;
import cn.tolim.brainid.platform.sdk.client.BrainIdPdpOperations;
import cn.tolim.brainid.platform.sdk.model.AccessMode;
import cn.tolim.brainid.platform.sdk.model.AuthorizationApplication;
import cn.tolim.brainid.platform.sdk.model.AuthorizationCheckRequest;
import cn.tolim.brainid.platform.sdk.model.AuthorizationCheckResponse;
import cn.tolim.brainid.platform.sdk.model.AuthorizationDataObligation;
import cn.tolim.brainid.platform.sdk.model.AuthorizationItem;
import cn.tolim.brainid.platform.sdk.model.AuthorizationResult;
import cn.tolim.brainid.platform.sdk.model.AuthorizationSnapshotResponse;
import cn.tolim.brainid.platform.sdk.model.AuthorizationSubject;
import cn.tolim.brainid.platform.sdk.model.AuthorizationVersion;
import cn.tolim.brainid.platform.sdk.model.DataRequest;
import cn.tolim.brainid.platform.sdk.model.DataScope;
import cn.tolim.brainid.platform.sdk.model.DecisionMode;
import cn.tolim.brainid.platform.sdk.model.DecisionReason;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcAuthorizationRequest;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcIdToken;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcTokenSet;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcUserInfo;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BrainIdSsoFilterTest {

    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");

    private FakeOidc oidc;
    private FakePdp pdp;
    private BrainIdSsoConfiguration configuration;
    private BrainIdSsoFilter filter;

    @BeforeEach
    void setUp() {
        oidc = new FakeOidc(NOW);
        pdp = new FakePdp(NOW);
        configuration = BrainIdSsoConfiguration.builder(oidc, pdp)
                .redirectUri(URI.create("https://app.example/brainid/callback"))
                .postLogoutRedirectUri(URI.create("https://app.example/after-logout"))
                .permissionResolver(BrainIdPermissionRules.builder()
                        .rule("GET", "/api/orders", "api:order:read")
                        .build())
                .dataRequestResolver(request -> DataRequest.of("order", "read"))
                .clock(Clock.fixed(NOW, ZoneOffset.UTC))
                .build();
        filter = new BrainIdSsoFilter(configuration);
    }

    @Test
    void unauthenticatedBrowserRedirectsToLogin() throws Exception {
        MockHttpServletRequest request = request("GET", "/app/orders");
        MockHttpServletResponse response = new MockHttpServletResponse();
        RecordingChain chain = new RecordingChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getRedirectedUrl())
                .isEqualTo("/brainid/login?returnUrl=%2Fapp%2Forders");
        assertThat(chain.invoked).isFalse();
    }

    @Test
    void unauthenticatedJsonRequestGets401() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/orders");
        request.addHeader("Accept", "application/json");
        MockHttpServletResponse response = new MockHttpServletResponse();
        RecordingChain chain = new RecordingChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(chain.invoked).isFalse();
    }

    @Test
    void unauthenticatedPostGets401WithoutRedirect() throws Exception {
        MockHttpServletRequest request = request("POST", "/api/orders");
        MockHttpServletResponse response = new MockHttpServletResponse();
        RecordingChain chain = new RecordingChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getRedirectedUrl()).isNull();
        assertThat(chain.invoked).isFalse();
    }

    @Test
    void loginRedirectsToBrainIdWithStateAndPkce() throws Exception {
        MockHttpServletRequest request = request("GET", "/brainid/login");
        request.setParameter("returnUrl", "/app/orders");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new RecordingChain());

        assertThat(response.getRedirectedUrl())
                .startsWith("https://idp.example/authorize?state=");
        assertThat(oidc.authorizationRequest).isNotNull();
        assertThat(oidc.authorizationRequest.state()).isNotBlank();
        assertThat(oidc.authorizationRequest.nonce()).isNotBlank();
        assertThat(oidc.authorizationRequest.codeVerifier()).isNotBlank();
        assertThat(request.getSession(false)).isNotNull();
        assertThat(request.getSession(false)
                .getAttribute(BrainIdSsoContext.LOGIN_STATE_ATTRIBUTE)).isNotNull();
    }

    @Test
    void callbackCompletesLoginAndExposesSession() throws Exception {
        LoginResult login = login();

        assertThat(login.response().getRedirectedUrl()).isEqualTo("/app/orders");
        assertThat(oidc.exchangeCode).isEqualTo("code-1");
        assertThat(oidc.exchangeVerifier)
                .isEqualTo(oidc.authorizationRequest.codeVerifier());
        assertThat(oidc.expectedNonce)
                .isEqualTo(oidc.authorizationRequest.nonce());
        assertThat(pdp.snapshotToken).isEqualTo("access-1");

        BrainIdSsoSession session = BrainIdSsoContext.session(login.request());
        assertThat(session).isNotNull();
        assertThat(session.userId()).isEqualTo("u-1");
        assertThat(session.displayName()).isEqualTo("Zhang San");
        assertThat(session.email()).isEqualTo("zhangsan@example.com");
        assertThat(session.permissions()).contains("api:order:read");
        assertThat(session.accessToken()).isEqualTo("access-1");
        assertThat(session.tenantVersion()).isEqualTo(7);
        assertThat(session.appVersion()).isEqualTo(3);
    }

    @Test
    void callbackWithWrongStateIsRejected() throws Exception {
        MockHttpServletRequest login = request("GET", "/brainid/login");
        MockHttpServletResponse loginResponse = new MockHttpServletResponse();
        filter.doFilter(login, loginResponse, new RecordingChain());
        MockHttpSession session = (MockHttpSession) login.getSession(false);

        MockHttpServletRequest callback = request("GET", "/brainid/callback");
        callback.setSession(session);
        callback.setParameter("code", "code-1");
        callback.setParameter("state", "wrong-state");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(callback, response, new RecordingChain());

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(oidc.exchangeCode).isNull();
    }

    @Test
    void protectedRequestRunsPdpCheckAndExposesContext() throws Exception {
        MockHttpServletRequest request = authenticatedRequest("GET", "/api/orders");
        MockHttpServletResponse response = new MockHttpServletResponse();
        RecordingChain chain = new RecordingChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.invoked).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(pdp.checkedToken).isEqualTo("access-1");
        assertThat(pdp.checkedCode).isEqualTo("api:order:read");
        assertThat(pdp.checkedData.dataset()).isEqualTo("order");
        assertThat(pdp.checkedData.action()).isEqualTo("read");
        assertThat(request.getAttribute(BrainIdSsoContext.SESSION_ATTRIBUTE))
                .isInstanceOf(BrainIdSsoSession.class);
        assertThat(request.getAttribute(BrainIdSsoContext.CHECK_ATTRIBUTE))
                .isInstanceOf(AuthorizationCheckResponse.class);
        assertThat(request.getAttribute(BrainIdSsoContext.DATA_ATTRIBUTE))
                .isInstanceOf(AuthorizationDataObligation.class);
    }

    @Test
    void unmappedPermissionIsDeniedByDefault() throws Exception {
        MockHttpServletRequest request = authenticatedRequest("GET", "/api/unmapped");
        MockHttpServletResponse response = new MockHttpServletResponse();
        RecordingChain chain = new RecordingChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(chain.invoked).isFalse();
    }

    @Test
    void deniedPermissionReturns403() throws Exception {
        pdp.allow = false;
        MockHttpServletRequest request = authenticatedRequest("GET", "/api/orders");
        MockHttpServletResponse response = new MockHttpServletResponse();
        RecordingChain chain = new RecordingChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(chain.invoked).isFalse();
    }

    @Test
    void expiredAccessTokenIsRefreshed() throws Exception {
        MockHttpServletRequest request = request("GET", "/api/orders");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(
                BrainIdSsoContext.SESSION_ATTRIBUTE,
                ssoSession(NOW.minusSeconds(1)));
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();
        RecordingChain chain = new RecordingChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.invoked).isTrue();
        assertThat(oidc.refreshToken).isEqualTo("refresh-1");
        assertThat(pdp.checkedToken).isEqualTo("access-2");
        BrainIdSsoSession refreshed = (BrainIdSsoSession) session.getAttribute(
                BrainIdSsoContext.SESSION_ATTRIBUTE);
        assertThat(refreshed.accessToken()).isEqualTo("access-2");
    }

    @Test
    void invalidRefreshRedirectsToLogin() throws Exception {
        oidc.refreshFailure = BrainIdOidcException.oauth(
                400, "invalid_grant", "refresh token expired");
        MockHttpServletRequest request = request("GET", "/api/orders");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(
                BrainIdSsoContext.SESSION_ATTRIBUTE,
                ssoSession(NOW.minusSeconds(1)));
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new RecordingChain());

        assertThat(response.getRedirectedUrl())
                .startsWith("/brainid/login?returnUrl=");
        assertThat(session.getAttribute(BrainIdSsoContext.SESSION_ATTRIBUTE)).isNull();
    }

    @Test
    void excludedPathPassesThroughWithoutLogin() throws Exception {
        BrainIdSsoConfiguration excluded = BrainIdSsoConfiguration.builder(oidc, pdp)
                .redirectUri(URI.create("https://app.example/brainid/callback"))
                .excludedPaths(List.of("/health/**"))
                .clock(Clock.fixed(NOW, ZoneOffset.UTC))
                .build();
        BrainIdSsoFilter excludedFilter = new BrainIdSsoFilter(excluded);
        MockHttpServletRequest request = request("GET", "/health/live");
        MockHttpServletResponse response = new MockHttpServletResponse();
        RecordingChain chain = new RecordingChain();

        excludedFilter.doFilter(request, response, chain);

        assertThat(chain.invoked).isTrue();
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void logoutRevokesTokenAndInvalidatesSession() throws Exception {
        MockHttpServletRequest request = request("GET", "/brainid/logout");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(
                BrainIdSsoContext.SESSION_ATTRIBUTE,
                ssoSession(NOW.plusSeconds(600)));
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new RecordingChain());

        assertThat(response.getRedirectedUrl()).isEqualTo("https://idp.example/logout");
        assertThat(oidc.revokedToken).isEqualTo("refresh-1");
        assertThat(oidc.revokedTokenType).isEqualTo("refresh_token");
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void snapshotForbiddenDuringLoginReturns403() throws Exception {
        pdp.snapshotFailure = BrainIdPdpException.http(403, null);
        LoginResult login = login();

        assertThat(login.response().getStatus()).isEqualTo(403);
        assertThat(BrainIdSsoContext.session(login.request())).isNull();
    }

    private LoginResult login() throws Exception {
        MockHttpServletRequest login = request("GET", "/brainid/login");
        login.setParameter("returnUrl", "/app/orders");
        MockHttpServletResponse loginResponse = new MockHttpServletResponse();
        filter.doFilter(login, loginResponse, new RecordingChain());

        String state = queryParameter(loginResponse.getRedirectedUrl(), "state");
        MockHttpSession session = (MockHttpSession) login.getSession(false);
        MockHttpServletRequest callback = request("GET", "/brainid/callback");
        callback.setSession(session);
        callback.setParameter("code", "code-1");
        callback.setParameter("state", state);
        MockHttpServletResponse callbackResponse = new MockHttpServletResponse();
        filter.doFilter(callback, callbackResponse, new RecordingChain());
        return new LoginResult(callback, callbackResponse);
    }

    private static MockHttpServletRequest authenticatedRequest(
            String method, String path) {
        MockHttpServletRequest request = request(method, path);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(
                BrainIdSsoContext.SESSION_ATTRIBUTE,
                ssoSession(NOW.plusSeconds(600)));
        request.setSession(session);
        return request;
    }

    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRequestURI(path);
        return request;
    }

    private static BrainIdSsoSession ssoSession(Instant expiresAt) {
        return new BrainIdSsoSession(
                "u-1",
                "zhangsan",
                "Zhang San",
                "zhangsan@example.com",
                "inst-1",
                "d-1",
                "session-1",
                "access-1",
                "Bearer",
                "refresh-1",
                "id-token-1",
                "openid profile",
                expiresAt,
                List.of("api:order:read"),
                7,
                3);
    }

    private static String queryParameter(String url, String name) {
        String query = URI.create(url).getRawQuery();
        for (String part : query.split("&")) {
            String[] pair = part.split("=", 2);
            if (pair.length == 2 && name.equals(pair[0])) {
                return URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
            }
        }
        throw new IllegalArgumentException("Missing query parameter: " + name);
    }

    private record LoginResult(
            MockHttpServletRequest request,
            MockHttpServletResponse response) {
    }

    private static final class RecordingChain implements FilterChain {

        private boolean invoked;

        @Override
        public void doFilter(ServletRequest request, ServletResponse response)
                throws IOException, ServletException {
            invoked = true;
        }
    }

    private static final class FakeOidc implements BrainIdOidcOperations {

        private final OidcTokenSet tokens;
        private final OidcTokenSet refreshedTokens;
        private final OidcIdToken idToken;
        private final OidcUserInfo userInfo;

        private OidcAuthorizationRequest authorizationRequest;
        private String exchangeCode;
        private String exchangeVerifier;
        private String expectedNonce;
        private String refreshToken;
        private String revokedToken;
        private String revokedTokenType;
        private BrainIdOidcException refreshFailure;

        private FakeOidc(Instant now) {
            this.tokens = new OidcTokenSet(
                    "access-1",
                    "Bearer",
                    "refresh-1",
                    "id-token-1",
                    "openid profile",
                    1800L,
                    now,
                    now.plusSeconds(1800));
            this.refreshedTokens = new OidcTokenSet(
                    "access-2",
                    "Bearer",
                    "refresh-2",
                    "id-token-2",
                    "openid profile",
                    1800L,
                    now,
                    now.plusSeconds(1800));
            this.idToken = new OidcIdToken(
                    "u-1",
                    "https://idp.example",
                    List.of("client-1"),
                    now.plusSeconds(300),
                    now,
                    "nonce-1",
                    Map.of("sub", "u-1"));
            this.userInfo = new OidcUserInfo(Map.of(
                    "sub", "u-1",
                    "userId", "u-1",
                    "user", "zhangsan",
                    "displayName", "Zhang San",
                    "email", "zhangsan@example.com",
                    "institution", "inst-1",
                    "departmentId", "d-1",
                    "online_ticket", "session-1"));
        }

        @Override
        public String authorizationUrl(OidcAuthorizationRequest request) {
            this.authorizationRequest = request;
            return "https://idp.example/authorize?state=" + request.state()
                    + "&nonce=" + request.nonce();
        }

        @Override
        public OidcTokenSet exchangeCode(
                String code, String codeVerifier, URI redirectUri) {
            this.exchangeCode = code;
            this.exchangeVerifier = codeVerifier;
            return tokens;
        }

        @Override
        public OidcTokenSet refresh(String refreshToken) {
            this.refreshToken = refreshToken;
            if (refreshFailure != null) {
                throw refreshFailure;
            }
            return refreshedTokens;
        }

        @Override
        public OidcUserInfo userInfo(String accessToken) {
            return userInfo;
        }

        @Override
        public OidcIdToken verifyIdToken(String idToken, String expectedNonce) {
            this.expectedNonce = expectedNonce;
            return this.idToken;
        }

        @Override
        public void revoke(String token, String tokenTypeHint) {
            this.revokedToken = token;
            this.revokedTokenType = tokenTypeHint;
        }

        @Override
        public URI endSessionUrl(
                String idToken, URI postLogoutRedirectUri, String state) {
            return URI.create("https://idp.example/logout");
        }
    }

    private static final class FakePdp implements BrainIdPdpOperations {

        private final Instant now;
        private boolean allow = true;
        private BrainIdPdpException snapshotFailure;
        private String snapshotToken;
        private String checkedToken;
        private String checkedCode;
        private DataRequest checkedData;

        private FakePdp(Instant now) {
            this.now = now;
        }

        @Override
        public AuthorizationCheckResponse check(
                String accessToken, AuthorizationCheckRequest request) {
            this.checkedToken = accessToken;
            this.checkedCode = request.requests().get(0).code();
            this.checkedData = request.requests().get(0).data();
            AuthorizationDataObligation data = allow
                    && request.requests().get(0).data() != null
                    ? new AuthorizationDataObligation(
                            "order", DataScope.ALL, null, List.of())
                    : null;
            return new AuthorizationCheckResponse(
                    allow,
                    DecisionMode.ALL,
                    new AuthorizationSubject(
                            "u-1", "zhangsan", "Zhang San", "d-1", "inst-1"),
                    new AuthorizationApplication(
                            "app", "App", AccessMode.RESTRICTED),
                    List.of(new AuthorizationResult(
                            checkedCode,
                            allow,
                            allow ? List.of() : List.of(DecisionReason.NOT_GRANTED),
                            List.of(),
                            data)),
                    new AuthorizationVersion(7, 3),
                    now.atOffset(ZoneOffset.UTC));
        }

        @Override
        public AuthorizationSnapshotResponse snapshot(String accessToken) {
            this.snapshotToken = accessToken;
            if (snapshotFailure != null) {
                throw snapshotFailure;
            }
            return new AuthorizationSnapshotResponse(
                    "app",
                    "App",
                    AccessMode.RESTRICTED,
                    List.of("api:order:read"),
                    List.of(),
                    List.of(),
                    List.of(),
                    new AuthorizationVersion(7, 3),
                    false);
        }
    }
}
