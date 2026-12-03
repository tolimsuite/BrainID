package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidRequestException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.RedirectMismatchException;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultRedirectResolverTest {

    private final DefaultRedirectResolver resolver = new DefaultRedirectResolver();

    @Test
    void rejectsRedirectThatIsNotRegistered() {
        BaseClientDetails client = client("https://client.example/callback");

        assertThatThrownBy(() -> resolver.resolveRedirect("https://evil.example/callback", client))
                .isInstanceOf(RedirectMismatchException.class);
    }

    @Test
    void rejectsClientWithoutRegisteredRedirectUris() {
        BaseClientDetails client = client(null);

        assertThatThrownBy(() -> resolver.resolveRedirect("https://evil.example/callback", client))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void usesSingleRegisteredRedirectWhenRequestOmitsIt() {
        BaseClientDetails client = client("https://client.example/callback");

        assertThat(resolver.resolveRedirect(null, client))
                .isEqualTo("https://client.example/callback");
    }

    private BaseClientDetails client(String redirectUri) {
        BaseClientDetails client = new BaseClientDetails("client-1", "", "openid",
                "authorization_code", "ROLE_CLIENT");
        if (redirectUri != null) {
            client.setRegisteredRedirectUri(Set.of(redirectUri));
        }
        return client;
    }
}
