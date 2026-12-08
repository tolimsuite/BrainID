package cn.tolim.brainid.authentication.feishu.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class FeishuAuthenticationPropertiesTest {

    private static final String APP_ID = "cli_test_app";
    private static final String APP_SECRET = "test-secret";
    private static final Duration STATE_TTL = Duration.ofMinutes(10);

    @Test
    void rejectsBlankAppId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(null, APP_SECRET, defaultEndpoint(), "", STATE_TTL))
                .withMessage("appId must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(" ", APP_SECRET, defaultEndpoint(), "", STATE_TTL))
                .withMessage("appId must not be blank");
    }

    @Test
    void rejectsBlankAppSecret() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(APP_ID, null, defaultEndpoint(), "", STATE_TTL))
                .withMessage("appSecret must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(APP_ID, " ", defaultEndpoint(), "", STATE_TTL))
                .withMessage("appSecret must not be blank");
    }

    @Test
    void rejectsBlankAuthorizationEndpoint() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(APP_ID, APP_SECRET, null, "", STATE_TTL))
                .withMessage("authorizationEndpoint must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(APP_ID, APP_SECRET, " ", "", STATE_TTL))
                .withMessage("authorizationEndpoint must not be blank");
    }

    @Test
    void treatsAnAbsentScopeAsEmpty() {
        FeishuAuthenticationProperties properties = properties(APP_ID, APP_SECRET, defaultEndpoint(), null, STATE_TTL);

        assertThat(properties.scope()).isEmpty();
    }

    @Test
    void stripsConfiguredScope() {
        FeishuAuthenticationProperties properties =
                properties(APP_ID, APP_SECRET, defaultEndpoint(), " contact:user.base:readonly ", STATE_TTL);

        assertThat(properties.scope()).isEqualTo("contact:user.base:readonly");
    }

    @Test
    void rejectsStateTtlOutsideTheAllowedRange() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(APP_ID, APP_SECRET, defaultEndpoint(), "", null))
                .withMessage("stateTtl must be between 1ms and PT30M but was null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(APP_ID, APP_SECRET, defaultEndpoint(), "", Duration.ZERO))
                .withMessage("stateTtl must be between 1ms and PT30M but was PT0S");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(APP_ID, APP_SECRET, defaultEndpoint(), "", Duration.ofMinutes(31)))
                .withMessage("stateTtl must be between 1ms and PT30M but was PT31M");
    }

    private static FeishuAuthenticationProperties properties(
            String appId, String appSecret, String authorizationEndpoint, String scope, Duration stateTtl) {
        return new FeishuAuthenticationProperties(appId, appSecret, authorizationEndpoint, scope, stateTtl);
    }

    private static String defaultEndpoint() {
        return FeishuAuthenticationProperties.DEFAULT_AUTHORIZATION_ENDPOINT;
    }
}