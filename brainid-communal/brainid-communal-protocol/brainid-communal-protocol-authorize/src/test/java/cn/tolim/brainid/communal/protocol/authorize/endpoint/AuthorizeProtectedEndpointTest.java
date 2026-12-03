package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthorizeProtectedEndpointTest {

    private final AuthorizeProtectedEndpoint endpoint = new AuthorizeProtectedEndpoint();

    @Test
    void rejectsForwardWhenRedirectUriIsMissing() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThatThrownBy(() -> endpoint.forwardProtectedForward(request))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("redirect URI is missing");
    }

    @Test
    void forwardsWithPostActionAndRedirectUri() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("redirect_uri", "https://app.example/callback");

        ModelAndView modelAndView = endpoint.forwardProtectedForward(request);

        assertThat(modelAndView.getViewName()).isEqualTo("authorize/protected/forward");
        assertThat(modelAndView.getModel())
                .containsEntry("redirect_uri", "https://app.example/callback")
                .containsEntry("action", "/apis/brainid.tolim.cn/v1alpha1/authz/protected");
    }
}
