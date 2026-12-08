package cn.tolim.brainid.communal.security.adapter.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class JwtAdapterPropertiesTest {

    private static final String SECRET_KEY = "synthetic-jwt-adapter-secret-key";
    private static final String SECRET_KEY_PROPERTY = "brainid.security.adapter.jwt.secret-key";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    void bindsDefaultLoginType() {
        runner.withPropertyValues(SECRET_KEY_PROPERTY + "=" + SECRET_KEY)
                .run(context -> {
                    JwtAdapterProperties properties = context.getBean(JwtAdapterProperties.class);

                    assertThat(properties.secretKey()).isEqualTo(SECRET_KEY);
                    assertThat(properties.loginType()).isEqualTo("login");
                });
    }

    @Test
    void bindsLoginTypeOverride() {
        runner.withPropertyValues(
                        SECRET_KEY_PROPERTY + "=" + SECRET_KEY,
                        "brainid.security.adapter.jwt.login-type=resource-server")
                .run(context -> {
                    JwtAdapterProperties properties = context.getBean(JwtAdapterProperties.class);

                    assertThat(properties.loginType()).isEqualTo("resource-server");
                });
    }

    @Test
    void failsStartupWhenSecretKeyIsMissing() {
        runner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasRootCauseMessage("brainid.security.adapter.jwt.secretKey must not be blank");
        });
    }

    @Test
    void failsStartupWhenSecretKeyIsEmpty() {
        runner.withPropertyValues(SECRET_KEY_PROPERTY + "=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("brainid.security.adapter.jwt.secretKey must not be blank");
                });
    }

    @Test
    void rejectsBlankLoginType() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JwtAdapterProperties(SECRET_KEY, " "))
                .withMessage("brainid.security.adapter.jwt.loginType must not be blank");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(JwtAdapterProperties.class)
    static class TestConfiguration {
    }
}