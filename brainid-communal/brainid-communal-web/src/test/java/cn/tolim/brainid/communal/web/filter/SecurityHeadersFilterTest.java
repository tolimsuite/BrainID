package cn.tolim.brainid.communal.web.filter;

import cn.tolim.brainid.communal.web.config.SecurityHeadersProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityHeadersFilterTest {

    private final SecurityHeadersProperties properties = new SecurityHeadersProperties();

    private final SecurityHeadersFilter filter = new SecurityHeadersFilter(properties);

    @Test
    void defaultHeadersAreAppliedToPlainHttpResponses() throws Exception {
        MockHttpServletResponse response = applyTo(new MockHttpServletRequest());

        assertThat(response.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(response.getHeader("X-Frame-Options")).isEqualTo("DENY");
        assertThat(response.getHeader("Referrer-Policy")).isEqualTo("no-referrer");
        assertThat(response.getHeader("Permissions-Policy"))
                .isEqualTo("geolocation=(), microphone=(), camera=()");
        assertThat(response.getHeader("Content-Security-Policy"))
                .isEqualTo("default-src 'self'; frame-ancestors 'none'");
        assertThat(response.getHeader("Strict-Transport-Security")).isNull();
    }

    @Test
    void strictTransportSecurityIsAddedForHttpsRequests() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSecure(true);

        MockHttpServletResponse response = applyTo(request);

        assertThat(response.getHeader("Strict-Transport-Security"))
                .isEqualTo("max-age=31536000; includeSubDomains");
    }

    @Test
    void forwardedHttpsSchemeAlsoAddsStrictTransportSecurity() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-Proto", "https");

        MockHttpServletResponse response = applyTo(request);

        assertThat(response.getHeader("Strict-Transport-Security"))
                .isEqualTo("max-age=31536000; includeSubDomains");
    }

    @Test
    void configuredOverridesReplaceTheDefaultFrameAndContentSecurityPolicies() throws Exception {
        properties.setFrameOptions("SAMEORIGIN");
        properties.setContentSecurityPolicy("default-src 'none'");

        MockHttpServletResponse response = applyTo(new MockHttpServletRequest());

        assertThat(response.getHeader("X-Frame-Options")).isEqualTo("SAMEORIGIN");
        assertThat(response.getHeader("Content-Security-Policy")).isEqualTo("default-src 'none'");
    }

    private MockHttpServletResponse applyTo(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}