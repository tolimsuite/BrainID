package cn.tolim.brainid.communal.authentication.social.oauth.config;

import cn.tolim.brainid.communal.authentication.social.oauth.http.HttpConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthConfigTest {

    @Test
    void builderPreservesPlatformDefaults() {
        AuthConfig config = AuthConfig.builder().build();

        assertThat(config.getLoginType()).isEqualTo("CorpApp");
        assertThat(config.getLang()).isEqualTo("zh");
        assertThat(config.getAuthServerId()).isEqualTo("default");
    }

    @Test
    void httpConfigDefaultsToThreeSecondTimeout() {
        assertThat(new HttpConfig().getTimeout()).isEqualTo(3000);
        assertThat(HttpConfig.builder().build().getTimeout()).isEqualTo(3000);
    }
}
