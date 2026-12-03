package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import cn.tolim.brainid.communal.protocol.oauth20.provider.AuthorizationRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2RequestFactory;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2RequestValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.bind.support.SessionStatus;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthorizationEndpointAccessDeniedTest {

    @BeforeEach
    void bindAuthenticatedRequest() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");

        SignPrincipal principal = new SignPrincipal(user);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(
                WebConstants.AUTHENTICATION,
                new UsernamePasswordAuthenticationToken(principal, "n/a", List.of()));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void deniedApplicationRedirectsWithAccessDeniedAndOriginalState() {
        AuthorizationEndpoint endpoint = new AuthorizationEndpoint();
        ClientDetails client = mock(ClientDetails.class);
        ClientDetailsService clientDetailsService = mock(ClientDetailsService.class);
        when(clientDetailsService.loadClientByClientId("app-1", true)).thenReturn(client);

        Map<String, String> parameters = Map.of(
                "client_id", "app-1",
                "response_type", "code",
                "redirect_uri", "https://client.example/callback",
                "state", "state-123");
        AuthorizationRequest authorizationRequest = new AuthorizationRequest();
        authorizationRequest.setClientId("app-1");
        authorizationRequest.setResponseTypes(Set.of("code"));
        authorizationRequest.setState("state-123");
        authorizationRequest.setRequestParameters(parameters);
        OAuth2RequestFactory requestFactory = mock(OAuth2RequestFactory.class);
        when(requestFactory.createAuthorizationRequest(parameters))
                .thenReturn(authorizationRequest);

        RedirectResolver redirectResolver = mock(RedirectResolver.class);
        when(redirectResolver.resolveRedirect(
                "https://client.example/callback", client))
                .thenReturn("https://client.example/callback");

        ApplicationAccessGuard accessGuard = mock(ApplicationAccessGuard.class);
        when(accessGuard.isAllowed("app-1")).thenReturn(false);

        endpoint.setClientDetailsService(clientDetailsService);
        endpoint.setOAuth2RequestFactory(requestFactory);
        endpoint.setRedirectResolver(redirectResolver);
        endpoint.setOAuth2RequestValidator(mock(OAuth2RequestValidator.class));
        endpoint.setApplicationAccessGuard(accessGuard);

        ModelAndView result = endpoint.authorize(
                Map.of(), parameters, new UserInfo(), mock(SessionStatus.class));

        assertThat(result.getViewName())
                .startsWith("redirect:https://client.example/callback?")
                .contains("error=access_denied")
                .contains("state=state-123");
    }
}
