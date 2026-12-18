package cn.tolim.brainid.core.security.session;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

public class SsoSessionManager {

  private final SessionRegistry sessionRegistry;

  public SsoSessionManager(SessionRegistry sessionRegistry) {
    Assert.notNull(sessionRegistry, "The sessionRegistry cannot be null");
    this.sessionRegistry = sessionRegistry;
  }

  public void terminateUserSessions(String username) {
    if (!StringUtils.hasText(username)) {
      return;
    }
    for (SessionInformation session : sessionRegistry.getAllSessions(username, false)) {
      sessionRegistry.removeSessionInformation(session.getSessionId());
    }
  }
}
