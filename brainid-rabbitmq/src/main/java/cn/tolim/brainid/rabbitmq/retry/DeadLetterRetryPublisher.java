package cn.tolim.brainid.rabbitmq.retry;

import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class DeadLetterRetryPublisher {

  private final RabbitTemplate rabbitTemplate;

  public DeadLetterRetryPublisher(RabbitTemplate rabbitTemplate) {
    this.rabbitTemplate = rabbitTemplate;
  }

  public boolean publishToRetryQueue(Message deadLetterMessage, String retryQueueName) {
    int retryCount = retryCount(deadLetterMessage);
    if (retryCount >= RabbitMqConstants.MAX_RETRY_COUNT) {
      return false;
    }
    rabbitTemplate.send("", retryQueueName, createRetryMessage(deadLetterMessage, retryCount + 1));
    return true;
  }

  private int retryCount(Message message) {
    Object header = message.getMessageProperties().getHeader(RabbitMqConstants.RETRY_COUNT_HEADER);
    if (header == null) {
      return 0;
    }
    if (header instanceof Number number) {
      return Math.max(0, number.intValue());
    }
    try {
      return Math.max(0, Integer.parseInt(header.toString()));
    } catch (NumberFormatException exception) {
      return RabbitMqConstants.MAX_RETRY_COUNT;
    }
  }

  private Message createRetryMessage(Message deadLetterMessage, int retryCount) {
    return MessageBuilder.withBody(deadLetterMessage.getBody())
        .setContentType(deadLetterMessage.getMessageProperties().getContentType())
        .setContentEncoding(deadLetterMessage.getMessageProperties().getContentEncoding())
        .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
        .setHeader(RabbitMqConstants.RETRY_COUNT_HEADER, retryCount)
        .build();
  }
}
