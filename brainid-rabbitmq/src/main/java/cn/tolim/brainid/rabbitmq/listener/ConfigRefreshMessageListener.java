package cn.tolim.brainid.rabbitmq.listener;

import cn.tolim.brainid.rabbitmq.message.ConfigRefreshMessage;
import cn.tolim.brainid.support.configrefresh.ConfigRefreshListenerRunner;
import cn.tolim.brainid.support.util.JsonUtils;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class ConfigRefreshMessageListener {

  private final ConfigRefreshListenerRunner configRefreshListenerRunner;

  public ConfigRefreshMessageListener(ConfigRefreshListenerRunner configRefreshListenerRunner) {
    this.configRefreshListenerRunner = configRefreshListenerRunner;
  }

  @RabbitListener(queues = "#{configRefreshQueue.name}")
  public void onMessage(String payload) {
    ConfigRefreshMessage message = JsonUtils.readValue(payload, ConfigRefreshMessage.class);
    configRefreshListenerRunner.refresh(message.beanName());
  }
}
