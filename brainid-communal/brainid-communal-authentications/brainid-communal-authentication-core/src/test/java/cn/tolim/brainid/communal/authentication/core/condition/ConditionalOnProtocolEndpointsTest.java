package cn.tolim.brainid.communal.authentication.core.condition;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class ConditionalOnProtocolEndpointsTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(ProtocolEndpointProbeConfiguration.class);

    @Test
    void hidesEndpointConfigurationWhenTheSharedSwitchIsMissing() {
        contextRunner.run(context ->
                assertThat(context).doesNotHaveBean("protocolEndpointProbe"));
    }

    @Test
    void hidesEndpointConfigurationWhenTheSharedSwitchIsFalse() {
        contextRunner
                .withPropertyValues("brainid.protocol.endpoints.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean("protocolEndpointProbe"));
    }

    @Test
    void exposesEndpointConfigurationWhenTheSharedSwitchIsTrue() {
        contextRunner
                .withPropertyValues("brainid.protocol.endpoints.enabled=true")
                .run(context -> assertThat(context)
                        .hasSingleBean(ProtocolEndpointProbe.class));
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProtocolEndpoints
    static class ProtocolEndpointProbeConfiguration {

        @Bean
        ProtocolEndpointProbe protocolEndpointProbe() {
            return new ProtocolEndpointProbe();
        }
    }

    static final class ProtocolEndpointProbe {
    }
}
