package cn.tolim.brainid.communal.security.adapter.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import cn.dev33.satoken.jwt.SaJwtUtil;
import cn.tolim.brainid.communal.security.adapter.token.JwtTokenVerifier;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class SecurityAdapterConfigurationTest {

    private static final String SECRET_KEY = "synthetic-jwt-adapter-configuration-secret";
    private static final String LOGIN_ID = "synthetic-subject-0002";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(SecurityAdapterConfiguration.class);

    @Test
    void wiresVerifierWithConfiguredSecret() {
        runner.withPropertyValues("brainid.security.adapter.jwt.secret-key=" + SECRET_KEY)
                .run(context -> {
                    assertThat(context).hasSingleBean(JwtTokenVerifier.class);
                    JwtTokenVerifier verifier = context.getBean(JwtTokenVerifier.class);
                    String token = SaJwtUtil.createToken("login", LOGIN_ID, "web", 3600, Map.of(), SECRET_KEY);

                    assertThat(verifier.require(token)).isEqualTo(LOGIN_ID);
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
}