package cn.tolim.brainid.rabbitmq.listener;

import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.CONFIG_REFRESH_ROUTING_KEY;

import cn.tolim.brainid.rabbitmq.message.ConfigRefreshMessage;
import cn.tolim.brainid.rabbitmq.publisher.BrainIdRabbitMqPublisher;
import cn.tolim.brainid.support.configrefresh.ConfigRefreshRequest;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class ConfigRefreshRequestEventListener {

  private final BrainIdRabbitMqPublisher publisher;

  public ConfigRefreshRequestEventListener(BrainIdRabbitMqPublisher publisher) {
    this.publisher = publisher;
  }

  @EventListener
  public void onConfigRefreshRequest(ConfigRefreshRequest request) {
    publisher.publish(CONFIG_REFRESH_ROUTING_KEY, new ConfigRefreshMessage(request.beanName()));
  }
}
