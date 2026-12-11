package cn.tolim.brainid.support.configrefresh;

import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.i18n.Messages;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.CommandLineRunner;
import org.springframework.cloud.context.scope.refresh.RefreshScope;
import org.springframework.core.Ordered;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ConfigRefreshListenerRunner implements CommandLineRunner, Ordered, DisposableBean {

  public static final String CONFIG_REFRESH = "brainid-config-refresh";
  public static final String REFRESH_ALL = "__REFRESH_ALL__";
  private final Logger logger = LoggerFactory.getLogger(ConfigRefreshListenerRunner.class);
  private final RedisConnectionFactory connectionFactory;
  private final RedisMessageListenerContainer container = new RedisMessageListenerContainer();

  @Override
  public void run(String... args) {
    container.setConnectionFactory(connectionFactory);
    container.addMessageListener(
        (message, pattern) -> {
          String msg = new String(message.getBody(), StandardCharsets.UTF_8);
          logger.info(Messages.get("log.support.config.refresh"));
          RefreshScope bean = ApplicationContextHelp.getBean(RefreshScope.class);
          if (REFRESH_ALL.equals(msg)) {
            bean.refreshAll();
            return;
          }
          bean.refresh(msg);
        },
        new ChannelTopic(CONFIG_REFRESH));
    container.afterPropertiesSet();
    container.start();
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
