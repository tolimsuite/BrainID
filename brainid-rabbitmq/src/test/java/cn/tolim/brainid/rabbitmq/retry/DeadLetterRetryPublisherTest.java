package cn.tolim.brainid.rabbitmq.retry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class DeadLetterRetryPublisherTest {

  private static final String RETRY_QUEUE = RabbitMqConstants.MAIL_SEND_RETRY_QUEUE;
  private static final String PAYLOAD = "{\"sid\":\"abc\"}";

  private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
  private final DeadLetterRetryPublisher publisher = new DeadLetterRetryPublisher(rabbitTemplate);

  @Test
  void writesPayloadToRetryQueueWithIncrementedRetryCount() {
    Message source = message(null);

    boolean retried = publisher.publishToRetryQueue(source, RETRY_QUEUE);

    assertThat(retried).isTrue();
    ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
    verify(rabbitTemplate).send(eq(""), eq(RETRY_QUEUE), captor.capture());
    Message retriedMessage = captor.getValue();
    assertThat(retriedMessage.getBody()).isEqualTo(source.getBody());
    assertThat(retriedMessage.getMessageProperties().getContentType())
        .isEqualTo(MessageProperties.CONTENT_TYPE_TEXT_PLAIN);
    assertThat(retriedMessage.getMessageProperties().getDeliveryMode())
        .isEqualTo(MessageDeliveryMode.PERSISTENT);
    assertThat((Object) retriedMessage.getMessageProperties().getHeader(RabbitMqConstants.RETRY_COUNT_HEADER))
        .isEqualTo(1);
  }

  @Test
  void readsNumericRetryCountFromHeader() {
    Message source = message(2);

    publisher.publishToRetryQueue(source, RETRY_QUEUE);

    ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
    verify(rabbitTemplate).send(eq(""), eq(RETRY_QUEUE), captor.capture());
    assertThat((Object) captor.getValue().getMessageProperties().getHeader(RabbitMqConstants.RETRY_COUNT_HEADER))
        .isEqualTo(3);
  }

  @Test
  void stopsRetryingWhenRetryCountReachesLimit() {
    boolean retried = publisher.publishToRetryQueue(message(RabbitMqConstants.MAX_RETRY_COUNT), RETRY_QUEUE);

    assertThat(retried).isFalse();
    verifyNoInteractions(rabbitTemplate);
  }

  @Test
  void treatsUnparseableRetryCountAsExhausted() {
    Message source = message("not-a-number");

    boolean retried = publisher.publishToRetryQueue(source, RETRY_QUEUE);

    assertThat(retried).isFalse();
    verify(rabbitTemplate, never()).send(anyString(), anyString(), any(Message.class));
  }

  private static Message message(Object retryCount) {
    MessageBuilder builder = MessageBuilder.withBody(PAYLOAD.getBytes(StandardCharsets.UTF_8));
    builder.setContentType(MessageProperties.CONTENT_TYPE_TEXT_PLAIN);
    if (retryCount != null) {
      builder.setHeader(RabbitMqConstants.RETRY_COUNT_HEADER, retryCount);
    }
    return builder.build();
  }
}
