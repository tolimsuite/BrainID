package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpRequestMethodNotSupportedException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenEndpointTest {

    @Test
    void getIsRejectedByDefault() {
        TokenEndpoint endpoint = new TokenEndpoint();

        assertThatThrownBy(() -> endpoint.getAccessToken(Map.of(), new MockHttpServletRequest()))
                .isInstanceOf(HttpRequestMethodNotSupportedException.class);
    }
}