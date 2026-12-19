package cn.tolim.brainid.rabbitmq.listener;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import cn.tolim.brainid.rabbitmq.message.ConfigRefreshMessage;
import cn.tolim.brainid.rabbitmq.publisher.BrainIdRabbitMqPublisher;
import cn.tolim.brainid.support.configrefresh.ConfigRefreshListenerRunner;
import cn.tolim.brainid.support.configrefresh.ConfigRefreshRequest;
import cn.tolim.brainid.support.security.oidc.RedisOidcSessionRegistry;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.oauth2.client.oidc.session.OidcSessionInformation;
import org.springframework.security.oauth2.client.oidc.session.OidcSessionRegistry;

class RabbitMqMessageListenersTest {

  @Test
  void publishesConfigRefreshRequestsToRabbitMq() {
    BrainIdRabbitMqPublisher publisher = mock(BrainIdRabbitMqPublisher.class);
    ConfigRefreshRequestEventListener listener =
        new ConfigRefreshRequestEventListener(publisher);

    listener.onConfigRefreshRequest(new ConfigRefreshRequest("defaultSecurityFilterChain"));

    verify(publisher)
        .publish(
            RabbitMqConstants.CONFIG_REFRESH_ROUTING_KEY,
            new ConfigRefreshMessage("defaultSecurityFilterChain"));
  }

  @Test
  void refreshesTheConfiguredBeanWhenAContentMessageArrives() {
    ConfigRefreshListenerRunner runner = mock(ConfigRefreshListenerRunner.class);
    ConfigRefreshMessageListener listener = new ConfigRefreshMessageListener(runner);

    listener.onMessage("{\"beanName\":\"defaultSecurityFilterChain\"}");

    verify(runner).refresh("defaultSecurityFilterChain");
  }

  @Test
  void removesLocalSessionsForARevokedProviderSession() {
    @SuppressWarnings("unchecked")
    ObjectProvider<OidcSessionRegistry> oidcProvider = mock(ObjectProvider.class);
    @SuppressWarnings("unchecked")
    ObjectProvider<SessionRegistry> sessionProvider = mock(ObjectProvider.class);
    RedisOidcSessionRegistry oidcRegistry = mock(RedisOidcSessionRegistry.class);
    SessionRegistry sessionRegistry = mock(SessionRegistry.class);
    OidcSessionInformation information = mock(OidcSessionInformation.class);
    when(oidcProvider.getIfAvailable()).thenReturn(oidcRegistry);
    when(sessionProvider.getIfAvailable()).thenReturn(sessionRegistry);
    when(information.getSessionId()).thenReturn("client-session-1");
    when(oidcRegistry.removeByProviderSessionId("sid-hash"))
        .thenReturn(List.of(information));

    new SessionRevokedMessageListener(oidcProvider, sessionProvider)
        .onMessage("{\"sid\":\"sid-hash\"}");

    verify(sessionRegistry).removeSessionInformation("client-session-1");
  }

  @Test
  void ignoresSessionRevocationWhenTheAppHasNoOidcSessionRegistry() {
    @SuppressWarnings("unchecked")
    ObjectProvider<OidcSessionRegistry> oidcProvider = mock(ObjectProvider.class);
    @SuppressWarnings("unchecked")
    ObjectProvider<SessionRegistry> sessionProvider = mock(ObjectProvider.class);
    when(oidcProvider.getIfAvailable()).thenReturn(null);
    when(sessionProvider.getIfAvailable()).thenReturn(mock(SessionRegistry.class));

    new SessionRevokedMessageListener(oidcProvider, sessionProvider)
        .onMessage("{\"sid\":\"sid-hash\"}");

    verify(sessionProvider).getIfAvailable();
  }

  @Test
  void propagatesSessionRevocationFailureForRedelivery() {
    @SuppressWarnings("unchecked")
    ObjectProvider<OidcSessionRegistry> oidcProvider = mock(ObjectProvider.class);
    @SuppressWarnings("unchecked")
    ObjectProvider<SessionRegistry> sessionProvider = mock(ObjectProvider.class);
    RedisOidcSessionRegistry oidcRegistry = mock(RedisOidcSessionRegistry.class);
    when(oidcProvider.getIfAvailable()).thenReturn(oidcRegistry);
    when(sessionProvider.getIfAvailable()).thenReturn(mock(SessionRegistry.class));
    when(oidcRegistry.removeByProviderSessionId("sid-hash"))
        .thenThrow(new IllegalStateException("redis unavailable"));

    assertThatThrownBy(
            () ->
                new SessionRevokedMessageListener(oidcProvider, sessionProvider)
                    .onMessage("{\"sid\":\"sid-hash\"}"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("redis unavailable");
  }
}
