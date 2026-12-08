package cn.tolim.brainid.authentication.dingtalk.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class DingTalkAuthenticationPropertiesTest {

    private static final String CLIENT_ID = "test-client-id";
    private static final String CLIENT_SECRET = "test-client-secret";
    private static final String AUTHORIZATION_ENDPOINT = "https://login.dingtalk.com/oauth2/auth";
    private static final String SCOPE = "openid";
    private static final Duration STATE_TTL = Duration.ofMinutes(10);

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    void rejectsBlankClientId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(" ", CLIENT_SECRET, AUTHORIZATION_ENDPOINT, SCOPE, "", STATE_TTL))
                .withMessage("brainid.authentication.dingtalk.clientId must not be blank");
    }

    @Test
    void rejectsBlankClientSecret() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(CLIENT_ID, null, AUTHORIZATION_ENDPOINT, SCOPE, "", STATE_TTL))
                .withMessage("brainid.authentication.dingtalk.clientSecret must not be blank");
    }

    @Test
    void rejectsBlankEndpointAndScopeOverrides() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(CLIENT_ID, CLIENT_SECRET, "", SCOPE, "", STATE_TTL))
                .withMessage("brainid.authentication.dingtalk.authorizationEndpoint must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(CLIENT_ID, CLIENT_SECRET, AUTHORIZATION_ENDPOINT, " ", "", STATE_TTL))
                .withMessage("brainid.authentication.dingtalk.scope must not be blank");
    }

    @Test
    void treatsAnAbsentCorpIdAsEmpty() {
        DingTalkAuthenticationProperties properties =
                properties(CLIENT_ID, CLIENT_SECRET, AUTHORIZATION_ENDPOINT, SCOPE, null, STATE_TTL);

        assertThat(properties.corpId()).isEmpty();
    }

    @Test
    void stripsConfiguredCorpId() {
        DingTalkAuthenticationProperties properties =
                properties(CLIENT_ID, CLIENT_SECRET, AUTHORIZATION_ENDPOINT, SCOPE, " ding-corp ", STATE_TTL);

        assertThat(properties.corpId()).isEqualTo("ding-corp");
    }

    @Test
    void rejectsStateTtlOutsideTheAllowedRange() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(CLIENT_ID, CLIENT_SECRET, AUTHORIZATION_ENDPOINT, SCOPE, "", null))
                .withMessage("brainid.authentication.dingtalk.stateTtl must be between 1ms and PT30M but was null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(
                        CLIENT_ID, CLIENT_SECRET, AUTHORIZATION_ENDPOINT, SCOPE, "", Duration.ofMinutes(31)))
                .withMessage("brainid.authentication.dingtalk.stateTtl must be between 1ms and PT30M but was PT31M");
    }

    @Test
    void bindsDefaults() {
        runner.withPropertyValues(requiredProperties()).run(context -> {
            DingTalkAuthenticationProperties properties = context.getBean(DingTalkAuthenticationProperties.class);

            assertThat(properties.clientId()).isEqualTo(CLIENT_ID);
            assertThat(properties.clientSecret()).isEqualTo(CLIENT_SECRET);
            assertThat(properties.authorizationEndpoint()).isEqualTo(AUTHORIZATION_ENDPOINT);
            assertThat(properties.scope()).isEqualTo(SCOPE);
            assertThat(properties.corpId()).isEmpty();
            assertThat(properties.stateTtl()).isEqualTo(STATE_TTL);
        });
    }

    @Test
    void bindsOverrides() {
        runner.withPropertyValues(requiredProperties())
                .withPropertyValues(
                        "brainid.authentication.dingtalk.authorization-endpoint=https://login.example.com/oauth2/auth",
                        "brainid.authentication.dingtalk.scope=openid corpid",
                        "brainid.authentication.dingtalk.corp-id=ding-corp",
                        "brainid.authentication.dingtalk.state-ttl=5m")
                .run(context -> {
                    DingTalkAuthenticationProperties properties =
                            context.getBean(DingTalkAuthenticationProperties.class);

                    assertThat(properties.authorizationEndpoint())
                            .isEqualTo("https://login.example.com/oauth2/auth");
                    assertThat(properties.scope()).isEqualTo("openid corpid");
                    assertThat(properties.corpId()).isEqualTo("ding-corp");
                    assertThat(properties.stateTtl()).isEqualTo(Duration.ofMinutes(5));
                });
    }

    @Test
    void failsStartupWhenClientSecretIsMissing() {
        runner.withPropertyValues("brainid.authentication.dingtalk.client-id=" + CLIENT_ID)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("brainid.authentication.dingtalk.clientSecret must not be blank");
                });
    }

    private static String[] requiredProperties() {
        return new String[] {
            "brainid.authentication.dingtalk.client-id=" + CLIENT_ID,
            "brainid.authentication.dingtalk.client-secret=" + CLIENT_SECRET
        };
    }

    private static DingTalkAuthenticationProperties properties(
            String clientId,
            String clientSecret,
            String authorizationEndpoint,
            String scope,
            String corpId,
            Duration stateTtl) {
        return new DingTalkAuthenticationProperties(
                clientId, clientSecret, authorizationEndpoint, scope, corpId, stateTtl);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(DingTalkAuthenticationProperties.class)
    static class TestConfiguration {
    }
}