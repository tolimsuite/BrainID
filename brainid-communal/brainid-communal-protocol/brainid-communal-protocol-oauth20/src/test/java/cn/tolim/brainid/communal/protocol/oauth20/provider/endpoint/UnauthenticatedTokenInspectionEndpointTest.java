package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.core.http.HttpResponseAdapter;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.authentication.OAuth2ClientAuthenticator;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultTokenServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.ResourceServerTokenServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.store.InMemoryTokenStore;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;

import static org.assertj.core.api.Assertions.assertThat;

class UnauthenticatedTokenInspectionEndpointTest {

    @Test
    void introspectionRequiresClientAuthentication() throws Exception {
        DefaultTokenServices tokenServices = new DefaultTokenServices();
        tokenServices.setTokenStore(new InMemoryTokenStore());
        tokenServices.afterPropertiesSet();
        IntrospectEndpoint endpoint = new IntrospectEndpoint(
                new HttpResponseAdapter(), tokenServices, authenticator());
        MockHttpServletResponse response = new MockHttpServletResponse();

        endpoint.introspect(new MockHttpServletRequest(), response);

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(response.getContentAsString()).isEmpty();
    }

    @Test
    void checkTokenRequiresClientAuthentication() {
        CheckTokenEndpoint endpoint = new CheckTokenEndpoint(rejectingTokenServices(), authenticator());
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(endpoint.checkToken("token", new MockHttpServletRequest(), response)).isEmpty();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
    }

    private OAuth2ClientAuthenticator authenticator() {
        AuthenticationManager manager = (authentication) -> {
            throw new AssertionError("authentication must not run");
        };
        return new OAuth2ClientAuthenticator(manager);
    }

    private ResourceServerTokenServices rejectingTokenServices() {
        return new ResourceServerTokenServices() {
            @Override
            public OAuth2Authentication loadAuthentication(String accessToken) {
                throw new AssertionError("token lookup must not run");
            }

            @Override
            public OAuth2AccessToken readAccessToken(String accessToken) {
                throw new AssertionError("token lookup must not run");
            }
        };
    }
}
