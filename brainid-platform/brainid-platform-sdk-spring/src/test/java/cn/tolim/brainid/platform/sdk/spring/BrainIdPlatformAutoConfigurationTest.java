package cn.tolim.brainid.platform.sdk.spring;

import cn.tolim.brainid.platform.sdk.client.BrainIdOidcOperations;
import cn.tolim.brainid.platform.sdk.client.BrainIdPdpOperations;
import cn.tolim.brainid.platform.sdk.manifest.model.BrainIdManifest;
import cn.tolim.brainid.platform.sdk.servlet.BrainIdSsoConfiguration;
import cn.tolim.brainid.platform.sdk.servlet.BrainIdSsoFilter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.web.servlet.ServletRegistrationBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class BrainIdPlatformAutoConfigurationTest {

    private final WebApplicationContextRunner contextRunner =
            new WebApplicationContextRunner()
                    .withConfiguration(AutoConfigurations.of(
                            BrainIdPlatformAutoConfiguration.class))
                    .withBean(
                            BrainIdOidcOperations.class,
                            () -> mock(BrainIdOidcOperations.class))
                    .withBean(
                            BrainIdPdpOperations.class,
                            () -> mock(BrainIdPdpOperations.class))
                    .withPropertyValues(
                            "brainid.platform.redirect-uri="
                                    + "https://app.example/brainid/callback",
                            "brainid.platform.manifest-location="
                                    + "classpath:brainid-manifest.yaml",
                            "brainid.platform.permission-rules[0].method=GET",
                            "brainid.platform.permission-rules[0].path=/api/test",
                            "brainid.platform.permission-rules[0].permission=api:test:read");

    @Test
    void autoConfigurationRegistersFilterAndManifest() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(BrainIdManifest.class);
            assertThat(context).hasSingleBean(BrainIdSsoConfiguration.class);
            assertThat(context).hasBean("brainIdSsoFilterRegistration");
            assertThat(context).hasSingleBean(ServletRegistrationBean.class);

            BrainIdSsoConfiguration configuration =
                    context.getBean(BrainIdSsoConfiguration.class);
            assertThat(configuration.permissionResolver()).isNotNull();

            FilterRegistrationBean<?> registration = context.getBean(
                    "brainIdSsoFilterRegistration", FilterRegistrationBean.class);
            assertThat(registration.getFilter()).isInstanceOf(BrainIdSsoFilter.class);
            assertThat(context.getBean(BrainIdManifest.class).appId())
                    .isEqualTo("platform-test");
        });
    }
}
