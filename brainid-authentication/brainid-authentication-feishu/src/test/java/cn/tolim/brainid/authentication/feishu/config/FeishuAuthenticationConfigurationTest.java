package cn.tolim.brainid.authentication.feishu.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationProvider;
import cn.tolim.brainid.authentication.feishu.provider.FeishuOAuthClient;
import cn.tolim.brainid.authentication.feishu.state.FeishuAuthorizationStateStore;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import com.lark.oapi.Client;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class FeishuAuthenticationConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestInfrastructure.class);

    @Test
    void bindsCredentialsAndExposesFeishuProvider() {
        runner.withPropertyValues(
                        "brainid.authentication.feishu.app-id=cli_test_app",
                        "brainid.authentication.feishu.app-secret=test-secret")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    FeishuAuthenticationProperties properties =
                            context.getBean(FeishuAuthenticationProperties.class);
                    assertThat(properties.appId()).isEqualTo("cli_test_app");
                    assertThat(properties.appSecret()).isEqualTo("test-secret");
                    assertThat(properties.authorizationEndpoint())
                            .isEqualTo(FeishuAuthenticationProperties.DEFAULT_AUTHORIZATION_ENDPOINT);
                    assertThat(properties.scope()).isEmpty();
                    assertThat(properties.stateTtl()).isEqualTo(Duration.ofMinutes(10));
                    ExternalAuthenticationProvider provider = context.getBean(
                            "feishuAuthenticationProvider", ExternalAuthenticationProvider.class);
                    assertThat(provider.provider()).isEqualTo("feishu");
                    assertThat(context).hasSingleBean(Client.class);
                    assertThat(context).hasSingleBean(FeishuOAuthClient.class);
                    assertThat(context).hasSingleBean(FeishuAuthorizationStateStore.class);
                });
    }

    @Test
    void bindsAuthorizationStateStoreToTheCache() {
        runner.withPropertyValues(
                        "brainid.authentication.feishu.app-id=cli_test_app",
                        "brainid.authentication.feishu.app-secret=test-secret")
                .run(context -> {
                    FeishuAuthorizationStateStore store =
                            context.getBean(FeishuAuthorizationStateStore.class);

                    String state = store.issue("https://sso.example.com/callback");

                    assertThat(state).isNotBlank();
                    store.consume(state, "https://sso.example.com/callback");
                });
    }

    @Test
    void bindsCustomAuthorizationEndpointScopeAndStateTtl() {
        runner.withPropertyValues(
                        "brainid.authentication.feishu.app-id=cli_test_app",
                        "brainid.authentication.feishu.app-secret=test-secret",
                        "brainid.authentication.feishu.authorization-endpoint=https://login.example.com/feishu/authorize",
                        "brainid.authentication.feishu.scope=contact:user.base:readonly",
                        "brainid.authentication.feishu.state-ttl=5m")
                .run(context -> {
                    FeishuAuthenticationProperties properties =
                            context.getBean(FeishuAuthenticationProperties.class);

                    assertThat(properties.authorizationEndpoint())
                            .isEqualTo("https://login.example.com/feishu/authorize");
                    assertThat(properties.scope()).isEqualTo("contact:user.base:readonly");
                    assertThat(properties.stateTtl()).isEqualTo(Duration.ofMinutes(5));
                });
    }

    @Test
    void failsWhenCredentialsAreMissing() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Configuration(proxyBeanMethods = false)
    @Import(FeishuAuthenticationConfiguration.class)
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