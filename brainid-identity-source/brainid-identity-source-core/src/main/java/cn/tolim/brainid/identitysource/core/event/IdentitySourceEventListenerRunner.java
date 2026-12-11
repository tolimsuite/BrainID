package cn.tolim.brainid.identitysource.core.event;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Slf4j
@RequiredArgsConstructor
@Configuration
@ConditionalOnBean(IdentitySourceEventListener.class)
public class IdentitySourceEventListenerRunner
    implements CommandLineRunner, Ordered, DisposableBean {

  private final RedisConnectionFactory connectionFactory;
  private final IdentitySourceEventListener identitySourceEventListener;
  private final RedisMessageListenerContainer container = new RedisMessageListenerContainer();

  @Override
  public void run(String... args) {
    container.setConnectionFactory(connectionFactory);
    container.addMessageListener(
        (message, pattern) -> handle(new String(message.getBody(), StandardCharsets.UTF_8)),
        new ChannelTopic(IdentitySourceEventUtils.IDENTITY_SOURCE_EVENT));
    container.afterPropertiesSet();
    container.start();
  }

  private void handle(String body) {
    try {
      IdentitySourceEvent event = JsonUtils.readValue(body, IdentitySourceEvent.class);
      if (event == null || event.getIdentitySourceEventType() == null) {
        return;
      }
      switch (event.getIdentitySourceEventType()) {
        case REGISTER -> identitySourceEventListener.register(event.getId());
        case DESTROY -> identitySourceEventListener.destroy(event.getId());
        case SYNC -> identitySourceEventListener.sync(event.getId());
      }
    } catch (Exception e) {
      log.error(Messages.get("log.identity_source.event.process_failed"), e);
    }
  }

  @Override
  public int getOrder() {
    return HIGHEST_PRECEDENCE;
  }

  @Override
  public void destroy() throws Exception {
    container.destroy();
  }
}
