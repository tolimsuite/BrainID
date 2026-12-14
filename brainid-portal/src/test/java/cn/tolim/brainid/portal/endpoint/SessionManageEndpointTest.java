package cn.tolim.brainid.portal.endpoint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;

class SessionManageEndpointTest {

  private final SessionRegistry sessionRegistry = mock(SessionRegistry.class);

  private final SessionManageEndpoint endpoint = new SessionManageEndpoint(sessionRegistry);

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
    AuditContext.removeAuditContext();
  }

  @Test
  void expiresOnlyOwnedSessionsAndIgnoresUnknownIds() {
    UserDetails principal = authenticate("user-1");
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession currentSession = new MockHttpSession();
    request.setSession(currentSession);
    request.setParameter(
        "sessionIds",
        String.join(",", currentSession.getId(), "owned", "foreign", "unknown"));

    SessionInformation current = session("current", currentSession.getId());
    SessionInformation owned = session("owned-session", "owned");
    SessionInformation foreign = session("foreign-session", "foreign");
    when(sessionRegistry.getAllSessions(principal, false)).thenReturn(List.of(current, owned));
    when(sessionRegistry.getSessionInformation("owned")).thenReturn(owned);
    when(sessionRegistry.getSessionInformation("foreign")).thenReturn(foreign);
    when(sessionRegistry.getSessionInformation("unknown")).thenReturn(null);

    assertThat(endpoint.remove(request).getSuccess()).isTrue();

    verify(owned).expireNow();
    verify(current, never()).expireNow();
    verify(foreign, never()).expireNow();
  }

  @Test
  void rejectsBlankSessionList() {
    MockHttpServletRequest request = new MockHttpServletRequest();

    assertThatThrownBy(() -> endpoint.remove(request)).isInstanceOf(BrainIdException.class);
  }

  private static SessionInformation session(String principal, String sessionId) {
    SessionInformation session = mock(SessionInformation.class);
    when(session.getSessionId()).thenReturn(sessionId);
    return session;
  }

  private static UserDetails authenticate(String userId) {
    UserDetails principal =
        new UserDetails(
            userId,
            "alice",
            "",
            UserType.USER,
            true,
            true,
            true,
            true,
            List.of());
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
    return principal;
  }
}
