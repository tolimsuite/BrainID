package cn.tolim.brainid.portal.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.portal.service.UserService;
import cn.tolim.brainid.support.constant.BrainIdConstants;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetailsSource;
import cn.tolim.brainid.support.security.oidc.RedisOidcSessionRegistry;
import cn.tolim.brainid.support.security.savedredirect.HttpSessionRedirectCache;
import cn.tolim.brainid.support.security.savedredirect.RedirectCache;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

class PortalOidcLoginSuccessHandlerTest {

  private static final String API = BrainIdConstants.API_PATH;

  @AfterEach
  void cleanup() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void resumesSavedGetRequestAfterLogin() throws Exception {
    PortalOidcLoginSuccessHandler handler = handler();
    MockHttpServletRequest request =
        new MockHttpServletRequest("GET", API + "/authorize/cas/app-code/login");
    request.setParameter("service", "https://app.example.com/cas");
    new HttpSessionRedirectCache()
        .saveRedirect(request, new MockHttpServletResponse(), RedirectCache.RedirectType.REQUEST);
    MockHttpServletResponse response = new MockHttpServletResponse();

    handler.onAuthenticationSuccess(request, response, authentication("user-id"));

    assertThat(response.getRedirectedUrl())
        .startsWith(API + "/authorize/cas/app-code/login")
        .contains("service=https://app.example.com/cas");
  }

  @Test
  void replaysSavedPostRequestAsAutoSubmitForm() throws Exception {
    PortalOidcLoginSuccessHandler handler = handler();
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", API + "/authorize/saml/app-code/sso");
    request.setParameter("SAMLRequest", "abc+def");
    request.setParameter("RelayState", "relay-1");
    new HttpSessionRedirectCache()
        .saveRedirect(request, new MockHttpServletResponse(), RedirectCache.RedirectType.REQUEST);
    MockHttpServletResponse response = new MockHttpServletResponse();

    handler.onAuthenticationSuccess(request, response, authentication("user-id"));

    assertThat(response.getContentAsString())
        .contains("method=\"post\"")
        .contains("action=\"" + API + "/authorize/saml/app-code/sso\"")
        .contains("name=\"SAMLRequest\"")
        .contains("value=\"abc+def\"")
        .contains("name=\"RelayState\"")
        .contains("document.getElementById('resumeForm').submit()");
  }

  @Test
  void rekeysTheOidcSessionMappingAfterSessionIdChanges() throws Exception {
    RedisOidcSessionRegistry oidcSessionRegistry = mock(RedisOidcSessionRegistry.class);
    PortalOidcLoginSuccessHandler handler = handler(oidcSessionRegistry);
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession session = (MockHttpSession) request.getSession();
    String previousSessionId = session.getId();
    request.setRequestedSessionId(previousSessionId);
    session.changeSessionId();
    String currentSessionId = session.getId();
    assertThat(currentSessionId).isNotEqualTo(previousSessionId);

    handler.onAuthenticationSuccess(
        request, new MockHttpServletResponse(), authentication("user-id"));

    verify(oidcSessionRegistry).rekeySession(previousSessionId, currentSessionId);
  }

  private PortalOidcLoginSuccessHandler handler() {
    return handler(mock(RedisOidcSessionRegistry.class));
  }

  private PortalOidcLoginSuccessHandler handler(
      RedisOidcSessionRegistry oidcSessionRegistry) {
    UserService userService = mock(UserService.class);
    UserDetails user =
        new UserDetails(
            "user-id",
            "alice",
            "",
            null,
            true,
            true,
            true,
            true,
            AuthorityUtils.NO_AUTHORITIES);
    when(userService.getUserDetails("user-id")).thenReturn(user);
    WebAuthenticationDetailsSource detailsSource = mock(WebAuthenticationDetailsSource.class);
    GeoLocation geoLocation = mock(GeoLocation.class);
    when(geoLocation.getIp()).thenReturn("127.0.0.1");
    when(detailsSource.buildDetails(any()))
        .thenReturn(
            new WebAuthenticationDetails(
                "127.0.0.1",
                "session-id",
                null,
                geoLocation,
                new AuthenticationProvider("oidc", "OIDC"),
                LocalDateTime.now()));
    return new PortalOidcLoginSuccessHandler(
        userService,
        mock(UserRepository.class),
        mock(AuditEventPublish.class),
        detailsSource,
        oidcSessionRegistry);
  }

  private UsernamePasswordAuthenticationToken authentication(String subject) {
    OidcUser oidcUser = mock(OidcUser.class);
    when(oidcUser.getSubject()).thenReturn(subject);
    return UsernamePasswordAuthenticationToken.authenticated(oidcUser, null, List.of());
  }
}
