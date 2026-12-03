package cn.tolim.brainid.communal.protocol.extend.endpoint;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class ExtendedApiEndpointMappingTest {

    @Test
    void exposesExtendedApiAuthorizationAndMetadataRoutes() {
        assertThat(ExtendedApiAuthorizeEndpoint.class.getAnnotation(Controller.class)).isNotNull();
        assertThat(Arrays.stream(ExtendedApiAuthorizeEndpoint.class.getDeclaredMethods())
                .filter(method -> method.getName().equals("authorize"))
                .findFirst()
                .orElseThrow()
                .getAnnotation(GetMapping.class)
                .value())
                .containsExactly(ApiVersion.PREFIX + "/authz/api/{id}");

    }
}
