package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.web.security.CsrfProperties;
import cn.tolim.brainid.communal.web.security.CsrfTokenFilter;
import cn.tolim.brainid.communal.web.security.CsrfTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.core.Ordered;

import static org.assertj.core.api.Assertions.assertThat;

class CsrfAutoConfigurationTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(CsrfAutoConfiguration.class));

    @Test
    void filterIsRegisteredForEveryRequestAfterCorsAndSecurityHeaders() {
        FilterRegistrationBean<CsrfTokenFilter> registration =
                new CsrfAutoConfiguration().csrfTokenFilter(
                        new CsrfTokenService(new CsrfProperties()));

        assertThat(registration.getFilter()).isInstanceOf(CsrfTokenFilter.class);
        assertThat(registration.getUrlPatterns()).containsExactly("/*");
        assertThat(registration.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE + 30);
    }

    @Test
    void csrfStaysDisabledByDefault() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(CsrfTokenService.class);
            assertThat(context).doesNotHaveBean("csrfTokenFilter");
        });
    }

    @Test
    void enablingThePropertyRegistersTheServiceAndFilter() {
        contextRunner
                .withPropertyValues("brainid.web.csrf.enabled=true")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(CsrfTokenService.class);
                    assertThat(context).hasSingleBean(CsrfProperties.class);
                    assertThat(context).hasBean("csrfTokenFilter");
                });
    }
}