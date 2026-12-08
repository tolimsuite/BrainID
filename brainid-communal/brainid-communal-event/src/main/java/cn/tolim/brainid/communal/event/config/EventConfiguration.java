package cn.tolim.brainid.communal.event.config;

import java.time.Clock;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.event.persistence.MybatisOutboxEventRepository;
import cn.tolim.brainid.communal.event.persistence.MybatisWebhookDeliveryRepository;
import cn.tolim.brainid.communal.event.persistence.MybatisWebhookSubscriptionRepository;
import cn.tolim.brainid.communal.event.persistence.OutboxEventMapper;
import cn.tolim.brainid.communal.event.persistence.WebhookDeliveryMapper;
import cn.tolim.brainid.communal.event.persistence.WebhookSubscriptionMapper;
import cn.tolim.brainid.communal.event.repository.OutboxEventRepository;
import cn.tolim.brainid.communal.event.repository.WebhookDeliveryRepository;
import cn.tolim.brainid.communal.event.repository.WebhookSubscriptionRepository;
import cn.tolim.brainid.communal.event.service.EventPublisher;
import cn.tolim.brainid.communal.event.service.WebhookDispatcher;
import cn.tolim.brainid.communal.event.service.WebhookSubscriptionService;
import cn.tolim.brainid.communal.event.transport.OkHttpWebhookTransport;
import cn.tolim.brainid.communal.event.transport.WebhookTransport;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EventProperties.class)
@MapperScan(basePackageClasses = OutboxEventMapper.class)
public class EventConfiguration {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public OutboxEventRepository outboxEventRepository(OutboxEventMapper events) {
        return new MybatisOutboxEventRepository(events);
    }

    @Bean
    public WebhookSubscriptionRepository webhookSubscriptionRepository(WebhookSubscriptionMapper subscriptions) {
        return new MybatisWebhookSubscriptionRepository(subscriptions);
    }

    @Bean
    public WebhookDeliveryRepository webhookDeliveryRepository(WebhookDeliveryMapper deliveries) {
        return new MybatisWebhookDeliveryRepository(deliveries);
    }

    @Bean
    public EventPublisher eventPublisher(
            OutboxEventRepository events,
            WebhookSubscriptionRepository subscriptions,
            WebhookDeliveryRepository deliveries,
            JsonMapper jsonMapper,
            Clock clock,
            EventProperties properties) {
        return new EventPublisher(
                events, subscriptions, deliveries, jsonMapper, clock, properties.payloadMaxBytes());
    }

    @Bean
    public WebhookSubscriptionService webhookSubscriptionService(
            WebhookSubscriptionRepository subscriptions, CryptoFacade cryptoFacade, Clock clock) {
        return new WebhookSubscriptionService(subscriptions, cryptoFacade.hmacSignatures(), clock);
    }

    @Bean
    @ConditionalOnMissingBean(WebhookTransport.class)
    public WebhookTransport webhookTransport() {
        return new OkHttpWebhookTransport();
    }

    @Bean
    public WebhookDispatcher webhookDispatcher(
            WebhookDeliveryRepository deliveries,
            OutboxEventRepository events,
            WebhookSubscriptionRepository subscriptions,
            WebhookTransport webhookTransport,
            CryptoFacade cryptoFacade,
            JsonMapper jsonMapper,
            EventProperties properties) {
        return new WebhookDispatcher(
                deliveries,
                events,
                subscriptions,
                webhookTransport,
                cryptoFacade.hmacSignatures(),
                jsonMapper,
                properties.retryDelay());
    }
}