package cn.tolim.brainid.authentication.dingtalk.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationProvider;
import cn.tolim.brainid.authentication.dingtalk.provider.DingTalkAuthenticationProvider;
import cn.tolim.brainid.authentication.dingtalk.provider.DingTalkOAuthClient;
import cn.tolim.brainid.authentication.dingtalk.sdk.SdkDingTalkOAuthClient;
import cn.tolim.brainid.authentication.dingtalk.state.DingTalkAuthorizationStateStore;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class DingTalkAuthenticationConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestInfrastructure.class)
            .withPropertyValues(
                    "brainid.authentication.dingtalk.client-id=test-client-id",
                    "brainid.authentication.dingtalk.client-secret=test-client-secret");

    @Test
    void registersDingTalkAuthenticationProvider() {
        runner.run(context -> {
            ExternalAuthenticationProvider provider = context.getBean(ExternalAuthenticationProvider.class);

            assertThat(provider).isInstanceOf(DingTalkAuthenticationProvider.class);
            assertThat(provider.provider()).isEqualTo("dingtalk");
        });
    }

    @Test
    void registersOAuthClientSeam() {
        runner.run(context -> assertThat(context.getBean(DingTalkOAuthClient.class))
                .isInstanceOf(SdkDingTalkOAuthClient.class));
    }

    @Test
    void registersBothSdkClientsAndBindsProperties() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(com.aliyun.dingtalkoauth2_1_0.Client.class);
            assertThat(context).hasSingleBean(com.aliyun.dingtalkcontact_1_0.Client.class);
            assertThat(context.getBean(DingTalkAuthenticationProperties.class).clientId())
                    .isEqualTo("test-client-id");
        });
    }

    @Test
    void registersAnAuthorizationStateStore() {
        runner.run(context -> {
            DingTalkAuthorizationStateStore store = context.getBean(DingTalkAuthorizationStateStore.class);

            String state = store.issue("https://sso.example.com/callback");

            assertThat(state).isNotBlank();
            store.consume(state, "https://sso.example.com/callback");
        });
    }

    @Test
    void bindsCorpIdAndStateTtl() {
        runner.withPropertyValues(
                        "brainid.authentication.dingtalk.corp-id=ding-corp",
                        "brainid.authentication.dingtalk.state-ttl=5m")
                .run(context -> {
                    DingTalkAuthenticationProperties properties =
                            context.getBean(DingTalkAuthenticationProperties.class);

                    assertThat(properties.corpId()).isEqualTo("ding-corp");
                    assertThat(properties.stateTtl()).isEqualTo(Duration.ofMinutes(5));
                });
    }

    @Configuration(proxyBeanMethods = false)
    @Import(DingTalkAuthenticationConfiguration.class)
    static class TestInfrastructure {

        @Bean
        Cache cache() {
            return new InMemoryCache();
        }

        @Bean
        CryptoFacade cryptoFacade() {
            return CryptoFacade.create();
        }
    }
}