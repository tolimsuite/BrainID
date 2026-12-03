package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import cn.tolim.brainid.communal.protocol.oauth20.provider.AuthorizationRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2RequestFactory;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2RequestValidator;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.approval.UserApprovalHandler;
import cn.tolim.brainid.communal.protocol.oauth20.provider.code.AuthorizationCodeServices;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.support.SessionStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.ModelAndView;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthorizationEndpointTest {

    private static final String CLIENT_ID = "client-1";
    private static final String REDIRECT_URI = "https://client.example/callback";

    private ClientDetailsService clientDetailsService;
    private OAuth2RequestFactory requestFactory;
    private AuthorizationCodeServices authorizationCodeServices;
    private TokenGranter tokenGranter;
    private UserApprovalHandler approvalHandler;
    private MomentaryService momentaryService;
    private ClientDetails client;
    private UserInfo user;
    private MockHttpServletRequest request;
    private AuthorizationEndpoint endpoint;

    @BeforeEach
    void setUp() {
        clientDetailsService = mock(ClientDetailsService.class);
        requestFactory = mock(OAuth2RequestFactory.class);
        authorizationCodeServices = mock(AuthorizationCodeServices.class);
        tokenGranter = mock(TokenGranter.class);
        approvalHandler = mock(UserApprovalHandler.class);
        momentaryService = mock(MomentaryService.class);
        client = mock(ClientDetails.class);
        when(client.getClientId()).thenReturn(CLIENT_ID);
        when(clientDetailsService.loadClientByClientId(CLIENT_ID, true)).thenReturn(client);

        user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        user.setSessionId("session-1");

        request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        SignPrincipal principal = new SignPrincipal(user);
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, "n/a", List.of());
        request.getSession(true).setAttribute(WebConstants.AUTHENTICATION, authentication);

        endpoint = new AuthorizationEndpoint();
        endpoint.clientDetailsService = clientDetailsService;
        endpoint.oAuth2RequestFactory = requestFactory;
        endpoint.authorizationCodeServices = authorizationCodeServices;
        endpoint.momentaryService = momentaryService;
        endpoint.setTokenGranter(tokenGranter);
        endpoint.setRedirectResolver((requestedRedirect, details) -> REDIRECT_URI);
        endpoint.setUserApprovalHandler(approvalHandler);
        endpoint.setOAuth2RequestValidator(mock(OAuth2RequestValidator.class));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void getAuthorizationCodeRedirectsAccessDeniedWithoutIssuingCode() {
        AuthorizationRequest authorizationRequest = authorizationRequest("code");
        when(requestFactory.createAuthorizationRequest(any())).thenReturn(authorizationRequest);
        endpoint.setApplicationAccessGuard(denyingGuard());

        ModelAndView result = endpoint.authorize(
                new HashMap<>(), Map.of(), user, mock(SessionStatus.class));

        assertThat(result.getViewName())
                .startsWith("redirect:" + REDIRECT_URI + "?")
                .contains("error=access_denied")
                .contains("state=state-1")
                .doesNotContain("code=issued-code");
        verify(authorizationCodeServices, never()).createAuthorizationCode(any());
    }

    @Test
    void getImplicitAuthorizationRedirectsAccessDeniedWithoutIssuingToken() {
        AuthorizationRequest authorizationRequest = authorizationRequest("token");
        when(requestFactory.createAuthorizationRequest(any())).thenReturn(authorizationRequest);
        endpoint.setApplicationAccessGuard(denyingGuard());

        ModelAndView result = endpoint.authorize(
                new HashMap<>(), Map.of(), user, mock(SessionStatus.class));

        URI redirect = URI.create(result.getViewName().substring("redirect:".length()));
        assertThat(result.getViewName())
                .startsWith("redirect:" + REDIRECT_URI + "#");
        assertThat(redirect.getRawQuery()).isNull();
        assertThat(redirect.getRawFragment())
                .contains("error=access_denied", "state=state-1")
                .doesNotContain("access_token=");
        verify(tokenGranter, never()).grant(any(), any());
    }

    @Test
    void approvalRedirectsAccessDeniedWithoutIssuingCredentials() {
        AuthorizationRequest authorizationRequest = authorizationRequest("code");
        when(momentaryService.get("session-1", "authorizationRequest"))
                .thenReturn(authorizationRequest);
        endpoint.setApplicationAccessGuard(denyingGuard());

        Message<String> result = endpoint.authorizeApproveOrDeny(
                Map.of("user_oauth_approval", "true"), user);

        assertThat(result.getCode()).isEqualTo(Message.FAIL);
        assertThat(result.getMessage())
                .contains("error=access_denied")
                .contains("state=state-1")
                .doesNotContain("code=issued-code");
        verify(authorizationCodeServices, never()).createAuthorizationCode(any());
        verify(tokenGranter, never()).grant(any(), any());
    }

    @Test
    void disabledEnforcementIssuesAuthorizationCodeAsBefore() {
        AuthorizationRequest authorizationRequest = authorizationRequest("code");
        when(requestFactory.createAuthorizationRequest(any())).thenReturn(authorizationRequest);
        when(requestFactory.createOAuth2Request(authorizationRequest))
                .thenReturn(mock(OAuth2Request.class));
        when(approvalHandler.checkForPreApproval(any(), any()))
                .thenReturn(authorizationRequest);
        when(approvalHandler.isApproved(any(), any())).thenReturn(true);
        when(authorizationCodeServices.createAuthorizationCode(any()))
                .thenReturn("issued-code");
        endpoint.setApplicationAccessGuard(ApplicationAccessGuard.disabled());

        ModelAndView result = endpoint.authorize(
                new HashMap<>(), Map.of(), user, mock(SessionStatus.class));

        assertThat(result.getViewName())
                .startsWith(REDIRECT_URI + "?")
                .contains("code=issued-code")
                .contains("state=state-1");
        verify(authorizationCodeServices).createAuthorizationCode(any());
    }

    private AuthorizationRequest authorizationRequest(String responseType) {
        AuthorizationRequest authorizationRequest = new AuthorizationRequest(
                CLIENT_ID, Set.of("openid"));
        authorizationRequest.setResponseTypes(Set.of(responseType));
        authorizationRequest.setRedirectUri(REDIRECT_URI);
        authorizationRequest.setState("state-1");
        Map<String, String> parameters = new HashMap<>();
        parameters.put("client_id", CLIENT_ID);
        parameters.put("redirect_uri", REDIRECT_URI);
        authorizationRequest.setRequestParameters(parameters);
        return authorizationRequest;
    }

    private ApplicationAccessGuard denyingGuard() {
        ApplicationAccessGuard guard = mock(ApplicationAccessGuard.class);
        when(guard.isAllowed(CLIENT_ID)).thenReturn(false);
        return guard;
    }
}
