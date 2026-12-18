package cn.tolim.brainid.rabbitmq.publisher;

import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import cn.tolim.brainid.support.util.JsonUtils;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class BrainIdRabbitMqPublisher {

  private final RabbitTemplate rabbitTemplate;

  public BrainIdRabbitMqPublisher(RabbitTemplate rabbitTemplate) {
    this.rabbitTemplate = rabbitTemplate;
  }

  public void publish(String routingKey, Object payload) {
    rabbitTemplate.convertAndSend(
        RabbitMqConstants.EVENTS_EXCHANGE, routingKey, JsonUtils.writeValueAsString(payload));
  }
}
