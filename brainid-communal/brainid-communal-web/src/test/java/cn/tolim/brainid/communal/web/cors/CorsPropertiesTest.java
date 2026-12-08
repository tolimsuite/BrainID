package cn.tolim.brainid.communal.web.cors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class CorsPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void bindsDisabledByDefaultWhenNoCorsPropertiesAreSet() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            CorsProperties properties = context.getBean(CorsProperties.class);
            assertThat(properties.allowedOrigins()).isEmpty();
            assertThat(properties.allowedMethods())
                    .containsExactly("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
            assertThat(properties.allowedHeaders()).containsExactly("*");
            assertThat(properties.allowCredentials()).isFalse();
            assertThat(properties.maxAge()).isEqualTo(1800);
        });
    }

    @Test
    void bindsConfiguredValues() {
        runner.withPropertyValues(
                        "brainid.web.cors.allowed-origins=https://app.example.com,https://admin.example.com",
                        "brainid.web.cors.allowed-methods=GET,POST",
                        "brainid.web.cors.allowed-headers=authorization,content-type",
                        "brainid.web.cors.allow-credentials=true",
                        "brainid.web.cors.max-age=600")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    CorsProperties properties = context.getBean(CorsProperties.class);
                    assertThat(properties.allowedOrigins())
                            .containsExactly("https://app.example.com", "https://admin.example.com");
                    assertThat(properties.allowedMethods()).containsExactly("GET", "POST");
                    assertThat(properties.allowedHeaders()).containsExactly("authorization", "content-type");
                    assertThat(properties.allowCredentials()).isTrue();
                    assertThat(properties.maxAge()).isEqualTo(600);
                });
    }

    @Test
    void failsStartupWhenWildcardOriginIsCombinedWithCredentials() {
        runner.withPropertyValues(
                        "brainid.web.cors.allowed-origins=*",
                        "brainid.web.cors.allow-credentials=true")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasRootCauseMessage(
                            "allowedOrigins must not contain '*' when allowCredentials is true");
                });
    }

    @Test
    void failsStartupWhenMaxAgeIsNegative() {
        runner.withPropertyValues("brainid.web.cors.max-age=-1")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasRootCauseMessage("maxAge must not be negative: -1");
                });
    }

    @Test
    void rejectsBlankOrigins() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CorsProperties(List.of(" "), List.of("GET"), List.of("*"), false, 1800))
                .withMessage("allowedOrigins must not contain a blank entry: [ ]");
    }

    @Test
    void rejectsNullLists() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CorsProperties(null, List.of("GET"), List.of("*"), false, 1800))
                .withMessage("allowedOrigins must not be null");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(CorsProperties.class)
    static class PropertiesConfiguration {
    }
}