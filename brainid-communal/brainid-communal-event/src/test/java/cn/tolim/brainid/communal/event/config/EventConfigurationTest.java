package cn.tolim.brainid.communal.event.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.communal.event.EventPostgresTestSupport;
import cn.tolim.brainid.communal.event.domain.OutboxEvent;
import cn.tolim.brainid.communal.event.domain.OutboxStatus;
import cn.tolim.brainid.communal.event.repository.OutboxEventRepository;
import cn.tolim.brainid.communal.event.repository.WebhookDeliveryRepository;
import cn.tolim.brainid.communal.event.repository.WebhookSubscriptionRepository;
import cn.tolim.brainid.communal.event.service.EventPublisher;
import cn.tolim.brainid.communal.event.service.WebhookDispatcher;
import cn.tolim.brainid.communal.event.service.WebhookSubscriptionService;
import cn.tolim.brainid.communal.event.transport.OkHttpWebhookTransport;
import cn.tolim.brainid.communal.event.transport.WebhookTransport;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.json.JsonMapper;

class EventConfigurationTest extends EventPostgresTestSupport {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestInfrastructure.class);

    @Test
    void wiresRepositoriesServicesAndDefaults() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(EventProperties.class);
            EventProperties properties = context.getBean(EventProperties.class);
            assertThat(properties.payloadMaxBytes()).isEqualTo(65_536);
            assertThat(properties.retryDelay()).isEqualTo(Duration.ofMinutes(1));
            assertThat(context).hasSingleBean(OutboxEventRepository.class);
            assertThat(context).hasSingleBean(WebhookSubscriptionRepository.class);
            assertThat(context).hasSingleBean(WebhookDeliveryRepository.class);
            assertThat(context).hasSingleBean(EventPublisher.class);
            assertThat(context).hasSingleBean(WebhookSubscriptionService.class);
            assertThat(context).hasSingleBean(WebhookDispatcher.class);
            assertThat(context).hasSingleBean(WebhookTransport.class);
            assertThat(context.getBean(WebhookTransport.class)).isInstanceOf(OkHttpWebhookTransport.class);

            WebhookSubscriptionService subscriptionService = context.getBean(WebhookSubscriptionService.class);
            subscriptionService.register("https://hooks.example.com/brainid", List.of("account.created"));
            OutboxEvent event = context.getBean(EventPublisher.class)
                    .append("account.created", "account", "42", Map.of("key", "value"));

            assertThat(event.status()).isEqualTo(OutboxStatus.PENDING);
            assertThat(deliveryEntitiesFor(event.id())).hasSize(1);
        });
    }

    @Configuration(proxyBeanMethods = false)
    @Import(EventConfiguration.class)
    static class TestInfrastructure {

        @Bean
        DataSource dataSource() {
            return dataSource;
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
            GlobalConfig globalConfig = new GlobalConfig()
                    .setBanner(false)
                    .setDbConfig(new GlobalConfig.DbConfig())
                    .setIdentifierGenerator(new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(NODE_ID)))
                    .setMetaObjectHandler(new AuditFieldHandler());

            MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
            factoryBean.setDataSource(dataSource);
            factoryBean.setConfiguration(new MybatisConfiguration());
            factoryBean.setGlobalConfig(globalConfig);
            factoryBean.setTransactionFactory(new JdbcTransactionFactory());
            return factoryBean.getObject();
        }

        @Bean
        JsonMapper jsonMapper() {
            return JSON_MAPPER;
        }

        @Bean(destroyMethod = "")
        CryptoFacade cryptoFacade() {
            return crypto();
        }
    }
}