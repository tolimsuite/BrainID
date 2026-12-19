package cn.tolim.brainid.rabbitmq.listener;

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
public class SessionRevokedDeadLetterQueueListener {

  private static final Logger logger =
      LoggerFactory.getLogger(SessionRevokedDeadLetterQueueListener.class);

  private final DeadLetterRetryPublisher deadLetterRetryPublisher;

  public SessionRevokedDeadLetterQueueListener(
      DeadLetterRetryPublisher deadLetterRetryPublisher) {
    this.deadLetterRetryPublisher = deadLetterRetryPublisher;
  }

  @RabbitListener(
      queues = RabbitMqConstants.SESSION_REVOKED_DEAD_LETTER_QUEUE,
      ackMode = "MANUAL")
  public void onMessage(Message message, Channel channel) throws IOException {
    long deliveryTag = message.getMessageProperties().getDeliveryTag();
    boolean retried;
    try {
      retried =
          deadLetterRetryPublisher.publishToRetryQueue(
              message, RabbitMqConstants.SESSION_REVOKED_RETRY_QUEUE);
    } catch (RuntimeException exception) {
      logger.error(
          Messages.get("log.rabbitmq.session_revoke_retry_publish_failed"), exception);
      channel.basicNack(deliveryTag, false, true);
      return;
    }
    if (!retried) {
      logger.error(Messages.get("log.rabbitmq.session_revoke_retry_exhausted"));
    }
    channel.basicAck(deliveryTag, false);
  }
}
