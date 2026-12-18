package cn.tolim.brainid.rabbitmq.publisher;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cn.tolim.brainid.rabbitmq.message.SessionRevokedMessage;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class BrainIdRabbitMqPublisherTest {

  private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);

  private final BrainIdRabbitMqPublisher publisher = new BrainIdRabbitMqPublisher(rabbitTemplate);

  @Test
  void publishesJsonPayloadToTheEventsExchange() {
    publisher.publish("brainid.session.revoked", new SessionRevokedMessage("sid-hash"));

    verify(rabbitTemplate)
        .convertAndSend(
            "brainid.events", "brainid.session.revoked", "{\"sid\":\"sid-hash\"}");
  }
}
