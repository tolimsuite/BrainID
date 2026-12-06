package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.interactive.SignService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.Authentication;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WsFedServiceTest {

    private static final String REALM = "https://rp.example";

    private static final String REPLY = "https://rp.example/callback";

    private final WsFedRealmRegistry realmRegistry = mock(WsFedRealmRegistry.class);

    private final WsFedTokenIssuer tokenIssuer = mock(WsFedTokenIssuer.class);

    private final SessionManager sessionManager = mock(SessionManager.class);

    private final SignService signService = mock(SignService.class);

    private final WsFedService service = new WsFedService(
            realmRegistry, tokenIssuer, sessionManager, signService);

    @Test
    void unauthenticatedSignInRedirectsToLoginWithReturnUrl() {
        WsFedRequest request = WsFedRequest.parse(
                "wsignin1.0", REALM, REPLY, "state 1", "https://home.example");

        WsFedOutcome outcome = service.handle(request, new MockHttpServletRequest());

        assertThat(outcome).isInstanceOf(WsFedOutcome.Redirect.class);
        String location = ((WsFedOutcome.Redirect) outcome).location();
        assertThat(location).startsWith(ApiVersion.PREFIX + "/sign/login?continue=");
        String returnUrl = decodeQuery(location).get("continue");
        Map<String, String> returned = decodeQuery(returnUrl);
        assertThat(returned).containsEntry("wa", "wsignin1.0")
                .containsEntry("wtrealm", REALM)
                .containsEntry("wreply", REPLY)
                .containsEntry("wctx", "state 1")
                .containsEntry("whr", "https://home.example");
        verifyNoInteractions(tokenIssuer);
    }

    @Test
    void expiredSessionSignInRedirectsToLogin() {
        MockHttpServletRequest httpRequest = requestWithPrincipal("session-1", user());
        when(sessionManager.get("session-1")).thenReturn(null);

        WsFedOutcome outcome = service.handle(
                WsFedRequest.parse("wsignin1.0", REALM, REPLY, null, null), httpRequest);

        assertThat(outcome).isInstanceOf(WsFedOutcome.Redirect.class);
        assertThat(((WsFedOutcome.Redirect) outcome).location())
                .startsWith(ApiVersion.PREFIX + "/sign/login?continue=");
        verifyNoInteractions(tokenIssuer);
    }

    @Test
    void authenticatedSignInBuildsFormPostWithIssuedResultAndContext() {
        UserInfo user = user();
        MockHttpServletRequest httpRequest = requestWithPrincipal("session-1", user);
        when(sessionManager.get("session-1")).thenReturn(new Session("session-1"));
        when(tokenIssuer.issue(any(WsFedRequest.class), any(UserInfo.class)))
                .thenReturn("<t:RequestedSecurityToken>assertion</t:RequestedSecurityToken>");
        WsFedRequest request = WsFedRequest.parse(
                "wsignin1.0", REALM, REPLY, "state-1", null);

        WsFedOutcome outcome = service.handle(request, httpRequest);

        assertThat(outcome).isInstanceOf(WsFedOutcome.FormPost.class);
        WsFedOutcome.FormPost formPost = (WsFedOutcome.FormPost) outcome;
        assertThat(formPost.action()).isEqualTo(REPLY);
        assertThat(formPost.wresult())
                .isEqualTo("<t:RequestedSecurityToken>assertion</t:RequestedSecurityToken>");
        assertThat(formPost.context()).isEqualTo("state-1");
        verify(tokenIssuer).issue(request, user);
    }

    @Test
    void signOutEndsTheSessionAndRedirectsToReplyUrlWithContext() {
        UserInfo user = user();
        MockHttpServletRequest httpRequest = requestWithPrincipal("session-1", user);
        MockHttpSession session = (MockHttpSession) httpRequest.getSession(false);

        WsFedOutcome outcome = service.handle(WsFedRequest.parse(
                "wsignout1.0", REALM, "https://rp.example/signout", "state-1", null), httpRequest);

        assertThat(outcome).isInstanceOf(WsFedOutcome.Redirect.class);
        assertThat(((WsFedOutcome.Redirect) outcome).location())
                .isEqualTo("https://rp.example/signout?wctx=state-1");
        assertThat(session.isInvalid()).isTrue();
        verify(sessionManager).terminate("session-1", "user-1", "alice");
        verify(signService).clearRememberMe(user);
        verifyNoInteractions(tokenIssuer);
    }

    @Test
    void signOutWithoutReplyUrlRedirectsToTheLoginEndpoint() {
        MockHttpServletRequest httpRequest = requestWithPrincipal("session-1", user());

        WsFedOutcome outcome = service.handle(
                WsFedRequest.parse("wsignout1.0", REALM, null, null, null), httpRequest);

        assertThat(outcome).isInstanceOf(WsFedOutcome.Redirect.class);
        assertThat(((WsFedOutcome.Redirect) outcome).location())
                .isEqualTo(ApiVersion.PREFIX + "/sign/login/get");
        verify(sessionManager).terminate("session-1", "user-1", "alice");
    }

    @Test
    void unknownRealmIsRejectedBeforeAnySessionWork() {
        doThrow(new ValidationException("WSFED_REALM_UNKNOWN",
                "wtrealm is not a registered application"))
                .when(realmRegistry).verifyRegistered(REALM);

        assertThatThrownBy(() -> service.handle(
                WsFedRequest.parse("wsignout1.0", REALM, null, null, null),
                new MockHttpServletRequest()))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "WSFED_REALM_UNKNOWN");
        verifyNoInteractions(tokenIssuer, sessionManager, signService);
    }

    private static MockHttpServletRequest requestWithPrincipal(String sessionId, UserInfo user) {
        SignPrincipal principal = mock(SignPrincipal.class);
        when(principal.getUserInfo()).thenReturn(user);
        when(principal.getSessionId()).thenReturn(sessionId);
        when(principal.isAuthenticated()).thenReturn(true);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(WebConstants.AUTHENTICATION, authentication);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        return request;
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        return user;
    }

    private static Map<String, String> decodeQuery(String url) {
        String query = url.substring(url.indexOf('?') + 1);
        Map<String, String> decoded = new LinkedHashMap<>();
        for (String pair : query.split("&")) {
            int separator = pair.indexOf('=');
            decoded.put(pair.substring(0, separator), URLDecoder.decode(
                    pair.substring(separator + 1), StandardCharsets.UTF_8));
        }
        return decoded;
    }
}