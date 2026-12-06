package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.web.config.SecurityHeadersProperties;
import cn.tolim.brainid.communal.web.filter.SecurityHeadersFilter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.core.Ordered;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityHeadersAutoConfigurationTest {

    @Test
    void filterIsRegisteredForEveryRequestAheadOfTheRemainingChain() {
        FilterRegistrationBean<SecurityHeadersFilter> registration =
                new SecurityHeadersAutoConfiguration()
                        .securityHeadersFilter(new SecurityHeadersProperties());

        assertThat(registration.getFilter()).isInstanceOf(SecurityHeadersFilter.class);
        assertThat(registration.getUrlPatterns()).containsExactly("/*");
        assertThat(registration.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE + 10);
    }
}