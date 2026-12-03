package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.web.autoconfigure.ApiRoutePrefixAutoConfiguration.ApiRoutePrefixFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class ApiRoutePrefixAutoConfigurationTest {

    @Test
    void allowsPrefixedApiRoutes() throws Exception {
        AtomicBoolean invoked = new AtomicBoolean();

        filter().doFilter(request(ApiVersion.PREFIX + "/resource"), new MockHttpServletResponse(),
                (request, response) -> invoked.set(true));

        assertThat(invoked).isTrue();
    }

    @Test
    void allowsManagementAndDocumentationPaths() throws Exception {
        AtomicBoolean invoked = new AtomicBoolean();

        filter().doFilter(request("/actuator/health"), new MockHttpServletResponse(),
                (request, response) -> invoked.set(true));

        assertThat(invoked).isTrue();
    }

    @Test
    void allowsHtmlPageEndpoints() throws Exception {
        AtomicBoolean invoked = new AtomicBoolean();

        filter().doFilter(request("/exception/error/404"), new MockHttpServletResponse(),
                (request, response) -> invoked.set(true));

        assertThat(invoked).isTrue();
    }

    private ApiRoutePrefixFilter filter() {
        return new ApiRoutePrefixFilter();
    }

    private MockHttpServletRequest request(String path) {
        return new MockHttpServletRequest("GET", path);
    }
}
