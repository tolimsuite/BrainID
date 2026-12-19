package cn.tolim.brainid.rabbitmq.config;

import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.CONFIG_REFRESH_QUEUE_BEAN;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.CONFIG_REFRESH_ROUTING_KEY;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.DEAD_LETTER_EXCHANGE;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.EVENTS_EXCHANGE;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.MAIL_DEAD_LETTER_QUEUE;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.MAIL_DEAD_LETTER_ROUTING_KEY;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.MAIL_SEND_QUEUE;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.MAIL_SEND_RETRY_QUEUE;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.MAIL_SEND_ROUTING_KEY;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.OUTBOUND_MESSAGE_TTL_MILLIS;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.RETRY_DELAY_MILLIS;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.SESSION_REVOKED_DEAD_LETTER_QUEUE;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.SESSION_REVOKED_QUEUE_BEAN;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.SESSION_REVOKED_RETRY_QUEUE;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.SESSION_REVOKED_ROUTING_KEY;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.SMS_DEAD_LETTER_QUEUE;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.SMS_DEAD_LETTER_ROUTING_KEY;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.SMS_SEND_QUEUE;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.SMS_SEND_RETRY_QUEUE;
import static cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants.SMS_SEND_ROUTING_KEY;

import java.util.HashMap;
import java.util.Map;
import org.springframework.amqp.core.AnonymousQueue;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RabbitMqTopologyConfiguration {

  @Bean
  public TopicExchange brainidEventsExchange() {
    return new TopicExchange(EVENTS_EXCHANGE, true, false);
  }

  @Bean
  public DirectExchange brainidDeadLetterExchange() {
    return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
  }

  @Bean
  public Queue mailSendQueue() {
    return outboundQueue(MAIL_SEND_QUEUE, MAIL_DEAD_LETTER_ROUTING_KEY);
  }

  @Bean
  public Queue smsSendQueue() {
    return outboundQueue(SMS_SEND_QUEUE, SMS_DEAD_LETTER_ROUTING_KEY);
  }

  @Bean
  public Queue mailDeadLetterQueue() {
    return new Queue(MAIL_DEAD_LETTER_QUEUE, true);
  }

  @Bean
  public Queue smsDeadLetterQueue() {
    return new Queue(SMS_DEAD_LETTER_QUEUE, true);
  }

  @Bean
  public Queue mailSendRetryQueue() {
    return retryQueue(MAIL_SEND_RETRY_QUEUE, MAIL_SEND_QUEUE);
  }

  @Bean
  public Queue smsSendRetryQueue() {
    return retryQueue(SMS_SEND_RETRY_QUEUE, SMS_SEND_QUEUE);
  }

  @Bean
  public Binding mailSendBinding(Queue mailSendQueue, TopicExchange brainidEventsExchange) {
    return BindingBuilder.bind(mailSendQueue).to(brainidEventsExchange).with(MAIL_SEND_ROUTING_KEY);
  }

  @Bean
  public Binding smsSendBinding(Queue smsSendQueue, TopicExchange brainidEventsExchange) {
    return BindingBuilder.bind(smsSendQueue).to(brainidEventsExchange).with(SMS_SEND_ROUTING_KEY);
  }

  @Bean
  public Binding mailDeadLetterBinding(
      Queue mailDeadLetterQueue, DirectExchange brainidDeadLetterExchange) {
    return BindingBuilder.bind(mailDeadLetterQueue)
        .to(brainidDeadLetterExchange)
        .with(MAIL_DEAD_LETTER_ROUTING_KEY);
  }

  @Bean
  public Binding smsDeadLetterBinding(
      Queue smsDeadLetterQueue, DirectExchange brainidDeadLetterExchange) {
    return BindingBuilder.bind(smsDeadLetterQueue)
        .to(brainidDeadLetterExchange)
        .with(SMS_DEAD_LETTER_ROUTING_KEY);
  }

  @Bean(name = CONFIG_REFRESH_QUEUE_BEAN)
  public AnonymousQueue configRefreshQueue() {
    return new AnonymousQueue();
  }

  @Bean
  public Binding configRefreshBinding(
      Queue configRefreshQueue, TopicExchange brainidEventsExchange) {
    return BindingBuilder.bind(configRefreshQueue)
        .to(brainidEventsExchange)
        .with(CONFIG_REFRESH_ROUTING_KEY);
  }

  @Bean(name = SESSION_REVOKED_QUEUE_BEAN)
  public AnonymousQueue sessionRevokedQueue() {
    Map<String, Object> arguments = new HashMap<>();
    arguments.put("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE);
    arguments.put("x-dead-letter-routing-key", SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY);
    return new AnonymousQueue(arguments);
  }

  @Bean
  public Binding sessionRevokedBinding(
      Queue sessionRevokedQueue, TopicExchange brainidEventsExchange) {
    return BindingBuilder.bind(sessionRevokedQueue)
        .to(brainidEventsExchange)
        .with(SESSION_REVOKED_ROUTING_KEY);
  }

  @Bean
  public Queue sessionRevokedDeadLetterQueue() {
    return new Queue(SESSION_REVOKED_DEAD_LETTER_QUEUE, true);
  }

  @Bean
  public Binding sessionRevokedDeadLetterBinding(
      Queue sessionRevokedDeadLetterQueue, DirectExchange brainidDeadLetterExchange) {
    return BindingBuilder.bind(sessionRevokedDeadLetterQueue)
        .to(brainidDeadLetterExchange)
        .with(SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY);
  }

  @Bean
  public Queue sessionRevokedRetryQueue() {
    Map<String, Object> arguments = new HashMap<>();
    arguments.put("x-message-ttl", RETRY_DELAY_MILLIS);
    arguments.put("x-dead-letter-exchange", EVENTS_EXCHANGE);
    arguments.put("x-dead-letter-routing-key", SESSION_REVOKED_ROUTING_KEY);
    return new Queue(SESSION_REVOKED_RETRY_QUEUE, true, false, false, arguments);
  }

  private Queue outboundQueue(String queueName, String deadLetterRoutingKey) {
    Map<String, Object> arguments = new HashMap<>();
    arguments.put("x-single-active-consumer", true);
    arguments.put("x-message-ttl", OUTBOUND_MESSAGE_TTL_MILLIS);
    arguments.put("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE);
    arguments.put("x-dead-letter-routing-key", deadLetterRoutingKey);
    return new Queue(queueName, true, false, false, arguments);
  }

  private Queue retryQueue(String queueName, String mainQueueName) {
    Map<String, Object> arguments = new HashMap<>();
    arguments.put("x-message-ttl", RETRY_DELAY_MILLIS);
    arguments.put("x-dead-letter-exchange", "");
    arguments.put("x-dead-letter-routing-key", mainQueueName);
    return new Queue(queueName, true, false, false, arguments);
  }
}
