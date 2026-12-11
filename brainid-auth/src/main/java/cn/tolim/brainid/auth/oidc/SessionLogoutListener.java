package cn.tolim.brainid.auth.oidc;

import org.jspecify.annotations.NonNull;
import org.springframework.context.ApplicationListener;
import org.springframework.session.events.SessionDestroyedEvent;

public class SessionLogoutListener implements ApplicationListener<SessionDestroyedEvent> {

  @Override
  public void onApplicationEvent(@NonNull SessionDestroyedEvent event) {
    sender.sendLogoutTokens(event.getSessionId());
  }

  private final BackChannelLogoutSender sender;

  public SessionLogoutListener(BackChannelLogoutSender sender) {
    this.sender = sender;
  }
}
