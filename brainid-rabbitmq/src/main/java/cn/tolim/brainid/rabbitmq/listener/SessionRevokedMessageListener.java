package cn.tolim.brainid.rabbitmq.listener;

import cn.tolim.brainid.rabbitmq.message.SessionRevokedMessage;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.oidc.RedisOidcSessionRegistry;
import cn.tolim.brainid.support.util.JsonUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.oauth2.client.oidc.session.OidcSessionInformation;
import org.springframework.security.oauth2.client.oidc.session.OidcSessionRegistry;
import org.springframework.stereotype.Component;

@Component
public class SessionRevokedMessageListener {

  private static final Logger logger =
      LoggerFactory.getLogger(SessionRevokedMessageListener.class);

  private final ObjectProvider<OidcSessionRegistry> oidcSessionRegistryProvider;

  private final ObjectProvider<SessionRegistry> sessionRegistryProvider;

  public SessionRevokedMessageListener(
      ObjectProvider<OidcSessionRegistry> oidcSessionRegistryProvider,
      ObjectProvider<SessionRegistry> sessionRegistryProvider) {
    this.oidcSessionRegistryProvider = oidcSessionRegistryProvider;
    this.sessionRegistryProvider = sessionRegistryProvider;
  }

  @RabbitListener(queues = "#{sessionRevokedQueue.name}")
  public void onMessage(String payload) {
    SessionRevokedMessage message = JsonUtils.readValue(payload, SessionRevokedMessage.class);
    OidcSessionRegistry oidcSessionRegistry = oidcSessionRegistryProvider.getIfAvailable();
    SessionRegistry sessionRegistry = sessionRegistryProvider.getIfAvailable();
    if (!(oidcSessionRegistry instanceof RedisOidcSessionRegistry redisSessionRegistry)
        || sessionRegistry == null) {
      return;
    }
    try {
      for (OidcSessionInformation session :
          redisSessionRegistry.removeByProviderSessionId(message.sid())) {
        sessionRegistry.removeSessionInformation(session.getSessionId());
      }
    } catch (RuntimeException exception) {
      logger.error(Messages.get("log.rabbitmq.session_revoke_failed"), exception);
      throw exception;
    }
  }
}
