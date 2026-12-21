package cn.tolim.brainid.mgt.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.mgt.service.setting.AdministratorService;
import cn.tolim.brainid.support.geo.GeoLocation;
import cn.tolim.brainid.support.security.authentication.AuthenticationProvider;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetailsSource;
import cn.tolim.brainid.support.security.oidc.RedisOidcSessionRegistry;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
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
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

class MgtOidcLoginSuccessHandlerTest {

  @AfterEach
  void cleanup() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void redirectsDeniedLoginThroughLogoutToForbiddenPage() throws Exception {
    AdministratorService administratorService = mock(AdministratorService.class);
    when(administratorService.getUserDetails("user-id")).thenReturn(null);
    MgtOidcLoginSuccessHandler handler =
        new MgtOidcLoginSuccessHandler(
            administratorService,
            mock(UserRepository.class),
            mock(AuditEventPublish.class),
            mock(WebAuthenticationDetailsSource.class),
            mock(RedisOidcSessionRegistry.class),
            "https://sso.example.com",
            "https://mgt.example.com/403");
    OidcUser oidcUser = mock(OidcUser.class);
    when(oidcUser.getSubject()).thenReturn("user-id");
    OidcIdToken idToken = mock(OidcIdToken.class);
    when(idToken.getTokenValue()).thenReturn("id-token");
    when(oidcUser.getIdToken()).thenReturn(idToken);
    UsernamePasswordAuthenticationToken authentication =
        UsernamePasswordAuthenticationToken.authenticated(oidcUser, null, List.of());
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession session = (MockHttpSession) request.getSession();
    MockHttpServletResponse response = new MockHttpServletResponse();

    handler.onAuthenticationSuccess(request, response, authentication);

    assertThat(response.getStatus()).isEqualTo(302);
    assertThat(response.getRedirectedUrl())
        .startsWith("https://sso.example.com/connect/logout?")
        .contains("id_token_hint=id-token")
        .contains("client_id=mgt")
        .contains("post_logout_redirect_uri=https://mgt.example.com/403");
    assertThat(session.isInvalid()).isTrue();
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  @Test
  void rekeysTheOidcSessionMappingAfterSessionIdChanges() throws Exception {
    AdministratorService administratorService = mock(AdministratorService.class);
    UserDetails user =
        new UserDetails(
            "user-id",
            "alice",
            "",
            UserType.ADMIN,
            true,
            true,
            true,
            true,
            AuthorityUtils.NO_AUTHORITIES);
    when(administratorService.getUserDetails("user-id")).thenReturn(user);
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
    RedisOidcSessionRegistry oidcSessionRegistry = mock(RedisOidcSessionRegistry.class);
    MgtOidcLoginSuccessHandler handler =
        new MgtOidcLoginSuccessHandler(
            administratorService,
            mock(UserRepository.class),
            mock(AuditEventPublish.class),
            detailsSource,
            oidcSessionRegistry,
            "https://sso.example.com",
            "https://mgt.example.com/403");
    OidcUser oidcUser = mock(OidcUser.class);
    when(oidcUser.getSubject()).thenReturn("user-id");
    UsernamePasswordAuthenticationToken authentication =
        UsernamePasswordAuthenticationToken.authenticated(oidcUser, null, List.of());
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession session = (MockHttpSession) request.getSession();
    String previousSessionId = session.getId();
    request.setRequestedSessionId(previousSessionId);
    session.changeSessionId();
    String currentSessionId = session.getId();
    assertThat(currentSessionId).isNotEqualTo(previousSessionId);

    handler.onAuthenticationSuccess(
        request, new MockHttpServletResponse(), authentication);

    verify(oidcSessionRegistry).rekeySession(previousSessionId, currentSessionId);
  }
}
