package cn.tolim.brainid.core.security.session;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;

class SsoSessionManagerTest {

  private final SessionRegistry sessionRegistry = mock(SessionRegistry.class);

  private final SsoSessionManager manager = new SsoSessionManager(sessionRegistry);

  @Test
  void removesEverySsoSessionForTheUser() {
    SessionInformation first = session("auth-session-1");
    SessionInformation second = session("auth-session-2");
    when(sessionRegistry.getAllSessions("alice", false)).thenReturn(List.of(first, second));

    manager.terminateUserSessions("alice");

    verify(sessionRegistry).removeSessionInformation("auth-session-1");
    verify(sessionRegistry).removeSessionInformation("auth-session-2");
  }

  @Test
  void ignoresBlankUsername() {
    manager.terminateUserSessions(" ");

    verifyNoInteractions(sessionRegistry);
  }

  private static SessionInformation session(String sessionId) {
    SessionInformation session = mock(SessionInformation.class);
    when(session.getSessionId()).thenReturn(sessionId);
    return session;
  }
}
