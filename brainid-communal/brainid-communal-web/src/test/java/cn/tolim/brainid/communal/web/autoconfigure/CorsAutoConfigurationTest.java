package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.web.security.CorsProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.filter.CorsFilter;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class CorsAutoConfigurationTest {

    private static final String ALLOWED_ORIGIN = "https://uc.tolim.cn";

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(CorsAutoConfiguration.class));

    @Test
    void corsStaysDisabledWithoutConfiguredOrigins() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean("apiCorsFilter");
        });
    }

    @Test
    void blankOriginsKeepCorsDisabled() {
        contextRunner
                .withPropertyValues("brainid.web.cors.allowed-origins=")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean("apiCorsFilter");
                });
    }

    @Test
    void configuredOriginsRegisterTheFilterForApiPathsOnly() {
        contextRunner
                .withPropertyValues("brainid.web.cors.allowed-origins=" + ALLOWED_ORIGIN)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    FilterRegistrationBean<?> registration =
                            context.getBean("apiCorsFilter", FilterRegistrationBean.class);
                    assertThat(registration.getFilter()).isInstanceOf(CorsFilter.class);
                    assertThat(registration.getUrlPatterns())
                            .containsExactly(ApiVersion.PREFIX + "/*");
                });
    }

    @Test
    void preflightForAnAllowedOriginReceivesCorsHeaders() throws Exception {
        CorsProperties properties = properties(List.of(ALLOWED_ORIGIN));
        MockHttpServletRequest request =
                new MockHttpServletRequest("OPTIONS", ApiVersion.PREFIX + "/uc/profile");
        request.addHeader(HttpHeaders.ORIGIN, ALLOWED_ORIGIN);
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PUT");
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "X-XSRF-TOKEN");
        MockHttpServletResponse response = new MockHttpServletResponse();

        applyFilter(properties, request, response, new AtomicBoolean());

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .isEqualTo(ALLOWED_ORIGIN);
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS)).contains("PUT");
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS))
                .contains("X-XSRF-TOKEN");
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
                .isEqualTo("true");
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE)).isEqualTo("3600");
    }

    @Test
    void preflightOutsideTheApiPrefixReceivesNoCorsHeaders() throws Exception {
        CorsProperties properties = properties(List.of(ALLOWED_ORIGIN));
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/metadata/version");
        request.addHeader(HttpHeaders.ORIGIN, ALLOWED_ORIGIN);
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET");
        MockHttpServletResponse response = new MockHttpServletResponse();

        applyFilter(properties, request, response, new AtomicBoolean());

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isNull();
    }

    @Test
    void preflightForADisallowedOriginIsRejectedWithoutCorsHeaders() throws Exception {
        CorsProperties properties = properties(List.of(ALLOWED_ORIGIN));
        MockHttpServletRequest request =
                new MockHttpServletRequest("OPTIONS", ApiVersion.PREFIX + "/uc/profile");
        request.addHeader(HttpHeaders.ORIGIN, "https://evil.example");
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PUT");
        MockHttpServletResponse response = new MockHttpServletResponse();

        applyFilter(properties, request, response, new AtomicBoolean());

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isNull();
    }

    @Test
    void simpleCrossOriginRequestWithinTheApiPrefixIsAnsweredWithTheOrigin() throws Exception {
        CorsProperties properties = properties(List.of(ALLOWED_ORIGIN));
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", ApiVersion.PREFIX + "/uc/profile");
        request.addHeader(HttpHeaders.ORIGIN, ALLOWED_ORIGIN);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        applyFilter(properties, request, response, forwarded);

        assertThat(forwarded).isTrue();
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .isEqualTo(ALLOWED_ORIGIN);
    }

    @Test
    void sameOriginRequestPassesThroughWithoutCorsHeaders() throws Exception {
        CorsProperties properties = properties(List.of(ALLOWED_ORIGIN));
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", ApiVersion.PREFIX + "/uc/profile");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean forwarded = new AtomicBoolean();

        applyFilter(properties, request, response, forwarded);

        assertThat(forwarded).isTrue();
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isNull();
    }

    @Test
    void originPatternsAllowMatchingSubdomains() throws Exception {
        CorsProperties properties = properties(List.of("https://*.tolim.cn"));
        MockHttpServletRequest request =
                new MockHttpServletRequest("OPTIONS", ApiVersion.PREFIX + "/uc/profile");
        request.addHeader(HttpHeaders.ORIGIN, ALLOWED_ORIGIN);
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET");
        MockHttpServletResponse response = new MockHttpServletResponse();

        applyFilter(properties, request, response, new AtomicBoolean());

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .isEqualTo(ALLOWED_ORIGIN);
    }

    @Test
    void configuredMaxAgeReplacesTheDefault() throws Exception {
        CorsProperties properties = properties(List.of(ALLOWED_ORIGIN));
        properties.setMaxAge(Duration.ofSeconds(1800));
        MockHttpServletRequest request =
                new MockHttpServletRequest("OPTIONS", ApiVersion.PREFIX + "/uc/profile");
        request.addHeader(HttpHeaders.ORIGIN, ALLOWED_ORIGIN);
        request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET");
        MockHttpServletResponse response = new MockHttpServletResponse();

        applyFilter(properties, request, response, new AtomicBoolean());

        assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE)).isEqualTo("1800");
    }

    private static CorsProperties properties(List<String> allowedOrigins) {
        CorsProperties properties = new CorsProperties();
        properties.setAllowedOrigins(allowedOrigins);
        properties.setAllowCredentials(true);
        return properties;
    }

    private static void applyFilter(CorsProperties properties, MockHttpServletRequest request,
                                    MockHttpServletResponse response, AtomicBoolean forwarded)
            throws Exception {
        FilterRegistrationBean<CorsFilter> registration =
                new CorsAutoConfiguration().apiCorsFilter(properties);
        registration.getFilter().doFilter(request, response,
                (filteredRequest, filteredResponse) -> forwarded.set(true));
    }
}