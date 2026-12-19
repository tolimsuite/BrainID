package cn.tolim.brainid.core.message.sms;

import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import cn.tolim.brainid.rabbitmq.retry.DeadLetterRetryPublisher;
import cn.tolim.brainid.support.i18n.Messages;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class SmsDeadLetterQueueListener {

  private static final Logger logger = LoggerFactory.getLogger(SmsDeadLetterQueueListener.class);

  private final DeadLetterRetryPublisher deadLetterRetryPublisher;

  public SmsDeadLetterQueueListener(DeadLetterRetryPublisher deadLetterRetryPublisher) {
    this.deadLetterRetryPublisher = deadLetterRetryPublisher;
  }

  @RabbitListener(queues = RabbitMqConstants.SMS_DEAD_LETTER_QUEUE, ackMode = "MANUAL")
  public void onMessage(Message message, Channel channel) throws IOException {
    long deliveryTag = message.getMessageProperties().getDeliveryTag();
    boolean retried;
    try {
      retried =
          deadLetterRetryPublisher.publishToRetryQueue(
              message, RabbitMqConstants.SMS_SEND_RETRY_QUEUE);
    } catch (RuntimeException exception) {
      logger.error(
          Messages.get("log.core.sms.dead_letter_retry_publish_failed"), exception);
      channel.basicNack(deliveryTag, false, true);
      return;
    }
    if (!retried) {
      logger.error(Messages.get("log.core.sms.dead_letter_retry_exhausted"));
    }
    channel.basicAck(deliveryTag, false);
  }
}
