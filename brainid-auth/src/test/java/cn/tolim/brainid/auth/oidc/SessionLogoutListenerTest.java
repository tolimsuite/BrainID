package cn.tolim.brainid.auth.oidc;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import cn.tolim.brainid.rabbitmq.message.SessionRevokedMessage;
import cn.tolim.brainid.rabbitmq.publisher.BrainIdRabbitMqPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.session.MapSession;
import org.springframework.session.events.SessionDestroyedEvent;

class SessionLogoutListenerTest {

  private final BackChannelLogoutSender sender = mock(BackChannelLogoutSender.class);
  private final BrainIdRabbitMqPublisher publisher = mock(BrainIdRabbitMqPublisher.class);
  private final SessionLogoutListener listener = new SessionLogoutListener(sender, publisher);

  @Test
  void publishesSessionRevocationToRabbitMqWhenTheAuthSessionIsDestroyed() {
    listener.onApplicationEvent(event("session-1"));

    verify(sender).sendLogoutTokens("session-1");
    verify(publisher)
        .publish(
            RabbitMqConstants.SESSION_REVOKED_ROUTING_KEY,
            new SessionRevokedMessage(BackChannelLogoutSender.hashSessionId("session-1")));
  }

  @Test
  void stillSendsBackChannelLogoutWhenRabbitMqPublishFails() {
    doThrow(new AmqpException("broker unavailable"))
        .when(publisher)
        .publish(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any());

    assertThatCode(() -> listener.onApplicationEvent(event("session-1")))
        .doesNotThrowAnyException();

    verify(sender).sendLogoutTokens("session-1");
  }

  private static SessionDestroyedEvent event(String sessionId) {
    return new SessionDestroyedEvent("test", new MapSession(sessionId));
  }
}
