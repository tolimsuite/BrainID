package cn.tolim.brainid.rabbitmq.listener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import cn.tolim.brainid.rabbitmq.retry.DeadLetterRetryPublisher;
import com.rabbitmq.client.Channel;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class SessionRevokedDeadLetterQueueListenerTest {

  private static final long DELIVERY_TAG = 23L;
  private static final String PAYLOAD = "{\"sid\":\"sid-hash\"}";

  private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
  private final Channel channel = mock(Channel.class);
  private final SessionRevokedDeadLetterQueueListener listener =
      new SessionRevokedDeadLetterQueueListener(new DeadLetterRetryPublisher(rabbitTemplate));

  @Test
  void retriesDeadLetterMessageAndAcknowledgesIt() throws Exception {
    listener.onMessage(deadLetterMessage(null), channel);

    ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
    verify(rabbitTemplate)
        .send(eq(""), eq(RabbitMqConstants.SESSION_REVOKED_RETRY_QUEUE), captor.capture());
    assertThat((Object) captor.getValue().getMessageProperties().getHeader(RabbitMqConstants.RETRY_COUNT_HEADER))
        .isEqualTo(1);
    assertThat(new String(captor.getValue().getBody(), StandardCharsets.UTF_8))
        .isEqualTo(PAYLOAD);
    verify(channel).basicAck(DELIVERY_TAG, false);
  }

  @Test
  void acknowledgesAndDropsMessageWhenRetriesAreExhausted() throws Exception {
    listener.onMessage(deadLetterMessage(RabbitMqConstants.MAX_RETRY_COUNT), channel);

    verify(rabbitTemplate, never()).send(anyString(), anyString(), any(Message.class));
    verify(channel).basicAck(DELIVERY_TAG, false);
  }

  @Test
  void requeuesMessageWhenRetryPublishFails() throws Exception {
    doThrow(new AmqpException("broker unavailable"))
        .when(rabbitTemplate)
        .send(anyString(), anyString(), any(Message.class));

    listener.onMessage(deadLetterMessage(null), channel);

    verify(channel).basicNack(DELIVERY_TAG, false, true);
    verify(channel, never()).basicAck(DELIVERY_TAG, false);
  }

  private static Message deadLetterMessage(Integer retryCount) {
    MessageBuilder builder = MessageBuilder.withBody(PAYLOAD.getBytes(StandardCharsets.UTF_8));
    builder.setContentType(MessageProperties.CONTENT_TYPE_TEXT_PLAIN);
    builder.setDeliveryTag(DELIVERY_TAG);
    if (retryCount != null) {
      builder.setHeader(RabbitMqConstants.RETRY_COUNT_HEADER, retryCount);
    }
    return builder.build();
  }
}
