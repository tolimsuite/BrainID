package cn.tolim.brainid.communal.web.routing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.core.contract.ApiVersion;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ApiPrefixFilterTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private final ApiPrefixFilter filter = new ApiPrefixFilter(jsonMapper);

    @Test
    void allowsPathUnderVersionedPrefix() throws Exception {
        MockHttpServletRequest request = get(ApiVersion.path("users/42"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsByteArray()).isEmpty();
    }

    @Test
    void rejectsUnprefixedRouteWithProblemEnvelope() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(get("/users/42"), response, chain);

        assertThat(chain.getRequest()).isNull();
        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        JsonNode body = jsonMapper.readTree(response.getContentAsByteArray());
        assertThat(body.get("status").asInt()).isEqualTo(404);
        assertThat(body.get("title").asString()).isEqualTo("Not Found");
        assertThat(body.get("code").asString()).isEqualTo("ROUTE_NOT_FOUND");
        assertThat(body.get("traceId").isNull()).isTrue();
    }

    @Test
    void attachesBoundTraceIdToRejection() throws Exception {
        RequestContext context = new RequestContext("4bf92f3577b34da6a3ce929d0e0e4736", null, null, null);
        MockHttpServletResponse response = new MockHttpServletResponse();

        RequestContexts.call(context, () -> {
            filter.doFilter(get("/users/42"), response, new MockFilterChain());
            return null;
        });

        JsonNode body = jsonMapper.readTree(response.getContentAsByteArray());
        assertThat(body.get("traceId").asString()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
    }

    @Test
    void exemptsOperationalDocumentationAndStaticPaths() throws Exception {
        List<String> exempt = List.of(
                "/", "/favicon.ico", "/error", "/actuator", "/actuator/health",
                "/swagger-ui", "/swagger-ui/index.html", "/v3/api-docs", "/v3/api-docs/swagger-config",
                "/webjars/swagger-ui/index.js", "/.well-known/openid-configuration",
                "/.well-known/oauth-authorization-server");
        for (String path : exempt) {
            MockHttpServletRequest request = get(path);
            MockFilterChain chain = new MockFilterChain();
            filter.doFilter(request, new MockHttpServletResponse(), chain);
            assertThat(chain.getRequest()).as("path %s should be exempt", path).isSameAs(request);
        }
    }

    @Test
    void doesNotExemptPathsThatOnlyShareAnExemptPrefix() throws Exception {
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(get("/actuators"), new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void rejectsBarePrefixWithoutTrailingSlash() throws Exception {
        String barePrefix = ApiVersion.PREFIX.substring(0, ApiVersion.PREFIX.length() - 1);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(get(barePrefix), new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void honorsContextPathForPrefixedRoute() throws Exception {
        MockHttpServletRequest request = get("/sso" + ApiVersion.path("users"));
        request.setContextPath("/sso");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
    }

    @Test
    void rejectsUnprefixedRouteBehindContextPath() throws Exception {
        MockHttpServletRequest request = get("/sso/users");
        request.setContextPath("/sso");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNull();
    }

    private static MockHttpServletRequest get(String path) {
        return new MockHttpServletRequest("GET", path);
    }
}