package cn.tolim.brainid.rabbitmq.config;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;

class RabbitMqTopologyConfigurationTest {

  private final RabbitMqTopologyConfiguration configuration = new RabbitMqTopologyConfiguration();
  private final TopicExchange exchange = configuration.brainidEventsExchange();

  @Test
  void outboundQueuesAreDurablePacedAndDeadLettered() {
    Queue mail = configuration.mailSendQueue();
    Queue sms = configuration.smsSendQueue();

    assertThat(mail.getName()).isEqualTo(RabbitMqConstants.MAIL_SEND_QUEUE);
    assertThat(mail.isDurable()).isTrue();
    assertThat(mail.getArguments())
        .containsEntry("x-single-active-consumer", true)
        .containsEntry("x-message-ttl", RabbitMqConstants.OUTBOUND_MESSAGE_TTL_MILLIS)
        .containsEntry("x-dead-letter-exchange", RabbitMqConstants.DEAD_LETTER_EXCHANGE);
    assertThat(sms.getName()).isEqualTo(RabbitMqConstants.SMS_SEND_QUEUE);
    assertThat(sms.isDurable()).isTrue();
  }

  @Test
  void outboundRetryQueuesAreDurableAndDeadLetterBackToMainQueues() {
    Queue mailRetry = configuration.mailSendRetryQueue();
    Queue smsRetry = configuration.smsSendRetryQueue();

    assertThat(mailRetry.getName()).isEqualTo(RabbitMqConstants.MAIL_SEND_RETRY_QUEUE);
    assertThat(mailRetry.isDurable()).isTrue();
    assertThat(mailRetry.getArguments())
        .containsEntry("x-message-ttl", RabbitMqConstants.RETRY_DELAY_MILLIS)
        .containsEntry("x-dead-letter-exchange", "")
        .containsEntry("x-dead-letter-routing-key", RabbitMqConstants.MAIL_SEND_QUEUE);
    assertThat(smsRetry.getName()).isEqualTo(RabbitMqConstants.SMS_SEND_RETRY_QUEUE);
    assertThat(smsRetry.isDurable()).isTrue();
    assertThat(smsRetry.getArguments())
        .containsEntry("x-message-ttl", RabbitMqConstants.RETRY_DELAY_MILLIS)
        .containsEntry("x-dead-letter-exchange", "")
        .containsEntry("x-dead-letter-routing-key", RabbitMqConstants.SMS_SEND_QUEUE);
  }

  @Test
  void sessionRevocationQueueDeadLettersToBoundDlqAndRetryBroadcastsAfterDelay() {
    Queue source = configuration.sessionRevokedQueue();
    Queue deadLetter = configuration.sessionRevokedDeadLetterQueue();
    Queue retry = configuration.sessionRevokedRetryQueue();

    assertThat(source.getArguments())
        .containsEntry("x-dead-letter-exchange", RabbitMqConstants.DEAD_LETTER_EXCHANGE)
        .containsEntry(
            "x-dead-letter-routing-key",
            RabbitMqConstants.SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY);
    assertThat(deadLetter.getName()).isEqualTo(RabbitMqConstants.SESSION_REVOKED_DEAD_LETTER_QUEUE);
    assertThat(deadLetter.isDurable()).isTrue();
    assertThat(
            configuration
                .sessionRevokedDeadLetterBinding(
                    deadLetter, configuration.brainidDeadLetterExchange())
                .getRoutingKey())
        .isEqualTo(RabbitMqConstants.SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY);
    assertThat(retry.getName()).isEqualTo(RabbitMqConstants.SESSION_REVOKED_RETRY_QUEUE);
    assertThat(retry.isDurable()).isTrue();
    assertThat(retry.getArguments())
        .containsEntry("x-message-ttl", RabbitMqConstants.RETRY_DELAY_MILLIS)
        .containsEntry("x-dead-letter-exchange", RabbitMqConstants.EVENTS_EXCHANGE)
        .containsEntry(
            "x-dead-letter-routing-key", RabbitMqConstants.SESSION_REVOKED_ROUTING_KEY);
  }

  @Test
  void outboundQueuesUseTheirRoutingKeys() {
    Binding mail =
        configuration.mailSendBinding(configuration.mailSendQueue(), exchange);
    Binding sms = configuration.smsSendBinding(configuration.smsSendQueue(), exchange);

    assertThat(mail.getRoutingKey()).isEqualTo(RabbitMqConstants.MAIL_SEND_ROUTING_KEY);
    assertThat(sms.getRoutingKey()).isEqualTo(RabbitMqConstants.SMS_SEND_ROUTING_KEY);
    assertThat(configuration.configRefreshBinding(configuration.configRefreshQueue(), exchange)
            .getRoutingKey())
        .isEqualTo(RabbitMqConstants.CONFIG_REFRESH_ROUTING_KEY);
    assertThat(
            configuration
                .sessionRevokedBinding(configuration.sessionRevokedQueue(), exchange)
                .getRoutingKey())
        .isEqualTo(RabbitMqConstants.SESSION_REVOKED_ROUTING_KEY);
  }
}
