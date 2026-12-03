package cn.tolim.brainid.communal.protocol.oauth20.provider.token;

import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.store.InMemoryTokenStore;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultTokenServicesTest {

    @Test
    void refreshTokenRotationRejectsReusedToken() {
        InMemoryTokenStore tokenStore = new InMemoryTokenStore();
        DefaultTokenServices services = services(tokenStore);
        OAuth2AccessToken initial = services.createAccessToken(authentication());
        String oldRefreshToken = initial.getRefreshToken().getValue();

        OAuth2AccessToken rotated = services.refreshAccessToken(oldRefreshToken, refreshRequest());
        String newRefreshToken = rotated.getRefreshToken().getValue();

        assertThat(newRefreshToken).isNotEqualTo(oldRefreshToken);
        assertThat(tokenStore.readRefreshToken(oldRefreshToken)).isNull();
        assertThat(tokenStore.readRefreshToken(newRefreshToken)).isNotNull();
        assertThatThrownBy(() -> services.refreshAccessToken(oldRefreshToken, refreshRequest()))
                .isInstanceOf(InvalidGrantException.class);
    }

    @Test
    void revokeRefreshTokenRequiresOwningClient() {
        InMemoryTokenStore tokenStore = new InMemoryTokenStore();
        DefaultTokenServices services = services(tokenStore);
        OAuth2AccessToken initial = services.createAccessToken(authentication());
        String refreshToken = initial.getRefreshToken().getValue();

        assertThat(services.revokeToken(refreshToken, "other-client")).isFalse();
        assertThat(tokenStore.readRefreshToken(refreshToken)).isNotNull();
        assertThat(services.revokeToken(refreshToken, "client-1")).isTrue();
        assertThat(tokenStore.readRefreshToken(refreshToken)).isNull();
        assertThat(tokenStore.readAccessToken(initial.getValue())).isNull();
    }

    private DefaultTokenServices services(InMemoryTokenStore tokenStore) {
        DefaultTokenServices services = new DefaultTokenServices();
        services.setTokenStore(tokenStore);
        services.setSupportRefreshToken(true);
        services.setAccessTokenValiditySeconds(3600);
        services.setRefreshTokenValiditySeconds(3600);
        return services;
    }

    private OAuth2Authentication authentication() {
        return new OAuth2Authentication(request(), null);
    }

    private OAuth2Request request() {
        return new OAuth2Request(
                Map.of(), "client-1", Set.of(), true, Set.of("openid"), Set.of(),
                null, Set.of("refresh_token"), null, null, Map.of());
    }

    private TokenRequest refreshRequest() {
        return new TokenRequest(Map.of(), "client-1", Set.of(), "refresh_token");
    }
}
