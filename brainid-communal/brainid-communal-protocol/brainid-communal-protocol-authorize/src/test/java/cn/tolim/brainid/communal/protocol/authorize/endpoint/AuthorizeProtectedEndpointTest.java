package cn.tolim.brainid.communal.protocol.authorize.endpoint;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThat;

class AuthorizeProtectedEndpointTest {

    private final AuthorizeProtectedEndpoint endpoint = new AuthorizeProtectedEndpoint();

    @Test
    void rendersAnErrorWhenTheRedirectUriIsMissing() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        ModelAndView modelAndView = endpoint.forwardProtectedForward(null, request);

        assertThat(modelAndView.getViewName()).isEqualTo("authorize/protected/forward");
        assertThat(modelAndView.getModel())
                .containsKey("error")
                .doesNotContainKey("redirect_uri");
    }

    @Test
    void forwardsWithPostActionAndRedirectUri() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("redirect_uri", "https://app.example/callback");

        ModelAndView modelAndView = endpoint.forwardProtectedForward("app-1", request);

        assertThat(modelAndView.getViewName()).isEqualTo("authorize/protected/forward");
        assertThat(modelAndView.getModel())
                .containsEntry("redirect_uri", "https://app.example/callback")
                .containsEntry("appId", "app-1")
                .containsEntry("action", "/apis/brainid.tolim.cn/v1alpha1/authz/protected");
    }
}