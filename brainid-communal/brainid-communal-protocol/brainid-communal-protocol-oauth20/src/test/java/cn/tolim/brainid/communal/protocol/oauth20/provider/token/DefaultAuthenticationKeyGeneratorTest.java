package cn.tolim.brainid.communal.protocol.oauth20.provider.token;

import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultAuthenticationKeyGeneratorTest {

    @Test
    void derivesStableSha256AuthenticationKey() {
        OAuth2Request request = new OAuth2Request(
                Map.of("grant_type", "authorization_code"),
                "client-1",
                Set.of(),
                true,
                Set.of("profile"),
                Set.of(),
                "https://client.example/callback",
                Set.of("code"),
                null,
                null,
                Map.of());
        OAuth2Authentication authentication = new OAuth2Authentication(request, null);
        DefaultAuthenticationKeyGenerator generator = new DefaultAuthenticationKeyGenerator();

        String key = generator.extractKey(authentication);

        assertThat(key).hasSize(64).matches("[0-9a-f]+");
        assertThat(generator.extractKey(authentication)).isEqualTo(key);
    }
}
