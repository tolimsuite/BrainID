package cn.tolim.brainid.auth.oidc;

import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import cn.tolim.brainid.rabbitmq.message.SessionRevokedMessage;
import cn.tolim.brainid.rabbitmq.publisher.BrainIdRabbitMqPublisher;
import cn.tolim.brainid.support.i18n.Messages;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.session.events.SessionDestroyedEvent;

public class SessionLogoutListener implements ApplicationListener<SessionDestroyedEvent> {

  private static final Logger logger = LoggerFactory.getLogger(SessionLogoutListener.class);

  @Override
  public void onApplicationEvent(@NonNull SessionDestroyedEvent event) {
    sender.sendLogoutTokens(event.getSessionId());
    try {
      publisher.publish(
          RabbitMqConstants.SESSION_REVOKED_ROUTING_KEY,
          new SessionRevokedMessage(BackChannelLogoutSender.hashSessionId(event.getSessionId())));
    } catch (RuntimeException exception) {
      logger.error(Messages.get("log.auth.oidc.session_revoked_publish_failed"), exception);
    }
  }

  private final BackChannelLogoutSender sender;

  private final BrainIdRabbitMqPublisher publisher;

  public SessionLogoutListener(
      BackChannelLogoutSender sender, BrainIdRabbitMqPublisher publisher) {
    this.sender = sender;
    this.publisher = publisher;
  }
}
