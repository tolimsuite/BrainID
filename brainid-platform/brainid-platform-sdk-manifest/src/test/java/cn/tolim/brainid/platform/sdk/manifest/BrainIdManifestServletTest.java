package cn.tolim.brainid.platform.sdk.manifest;

import cn.tolim.brainid.platform.sdk.manifest.model.BrainIdManifest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class BrainIdManifestServletTest {

    @Test
    void manifestIsServedAsJson() throws Exception {
        BrainIdManifest manifest = new BrainIdManifest(
                "order",
                "Order",
                "1",
                java.util.List.of(),
                java.util.List.of(),
                java.util.List.of(),
                java.util.List.of());
        BrainIdManifestServlet servlet = new BrainIdManifestServlet(manifest);
        MockHttpServletRequest request = new MockHttpServletRequest(
                "GET", BrainIdManifestServlet.MANIFEST_PATH);
        MockHttpServletResponse response = new MockHttpServletResponse();

        servlet.service(request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentType()).contains("application/json");
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(response.getContentAsString())
                .contains("\"appId\":\"order\"")
                .contains("\"appName\":\"Order\"");
    }
}
