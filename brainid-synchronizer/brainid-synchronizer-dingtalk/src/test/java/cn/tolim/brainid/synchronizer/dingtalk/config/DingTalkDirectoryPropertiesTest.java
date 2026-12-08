package cn.tolim.brainid.synchronizer.dingtalk.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class DingTalkDirectoryPropertiesTest {

    private static final String APP_KEY = "brainid.synchronizer.dingtalk.app-key=test-app-key";
    private static final String APP_SECRET = "brainid.synchronizer.dingtalk.app-secret=test-app-secret";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void bindsCredentialsAndDefaults() {
        runner.withPropertyValues(APP_KEY, APP_SECRET).run(context -> {
            assertThat(context).hasNotFailed();
            DingTalkDirectoryProperties properties = context.getBean(DingTalkDirectoryProperties.class);
            assertThat(properties.appKey()).isEqualTo("test-app-key");
            assertThat(properties.appSecret()).isEqualTo("test-app-secret");
            assertThat(properties.rootDepartmentId()).isEqualTo(1L);
            assertThat(properties.pageSize()).isEqualTo(100);
            assertThat(properties.baseUrl()).isEqualTo("https://oapi.dingtalk.com");
            assertThat(properties.language()).isEqualTo("zh_CN");
            assertThat(properties.tokenSafetyMarginSeconds()).isEqualTo(300L);
        });
    }

    @Test
    void bindsOverrides() {
        runner.withPropertyValues(
                        APP_KEY,
                        APP_SECRET,
                        "brainid.synchronizer.dingtalk.root-department-id=7",
                        "brainid.synchronizer.dingtalk.page-size=50",
                        "brainid.synchronizer.dingtalk.base-url=http://dingtalk.internal.example/",
                        "brainid.synchronizer.dingtalk.language=en_US",
                        "brainid.synchronizer.dingtalk.token-safety-margin-seconds=60")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    DingTalkDirectoryProperties properties =
                            context.getBean(DingTalkDirectoryProperties.class);
                    assertThat(properties.rootDepartmentId()).isEqualTo(7L);
                    assertThat(properties.pageSize()).isEqualTo(50);
                    assertThat(properties.baseUrl()).isEqualTo("http://dingtalk.internal.example");
                    assertThat(properties.language()).isEqualTo("en_US");
                    assertThat(properties.tokenSafetyMarginSeconds()).isEqualTo(60L);
                });
    }

    @Test
    void failsWhenCredentialsAreMissing() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Test
    void failsWhenAppKeyIsBlank() {
        runner.withPropertyValues("brainid.synchronizer.dingtalk.app-key=", APP_SECRET)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("appKey must not be blank");
                });
    }

    @Test
    void failsWhenAppSecretIsBlank() {
        runner.withPropertyValues(APP_KEY, "brainid.synchronizer.dingtalk.app-secret=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("appSecret must not be blank");
                });
    }

    @Test
    void failsWhenRootDepartmentIdIsNotPositive() {
        runner.withPropertyValues(APP_KEY, APP_SECRET,
                        "brainid.synchronizer.dingtalk.root-department-id=0")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("rootDepartmentId must be positive but was 0");
                });
    }

    @Test
    void failsWhenPageSizeIsBelowOne() {
        runner.withPropertyValues(APP_KEY, APP_SECRET,
                        "brainid.synchronizer.dingtalk.page-size=0")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("pageSize must be between 1 and 100 but was 0");
                });
    }

    @Test
    void failsWhenPageSizeIsAboveHundred() {
        runner.withPropertyValues(APP_KEY, APP_SECRET,
                        "brainid.synchronizer.dingtalk.page-size=101")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("pageSize must be between 1 and 100 but was 101");
                });
    }

    @Test
    void failsWhenBaseUrlIsBlank() {
        runner.withPropertyValues(APP_KEY, APP_SECRET,
                        "brainid.synchronizer.dingtalk.base-url=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("baseUrl must not be blank");
                });
    }

    @Test
    void failsWhenBaseUrlIsNotHttp() {
        runner.withPropertyValues(APP_KEY, APP_SECRET,
                        "brainid.synchronizer.dingtalk.base-url=ftp://dingtalk.example")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasRootCauseMessage(
                            "baseUrl must be an absolute http or https URL but was "
                                    + "ftp://dingtalk.example");
                });
    }

    @Test
    void failsWhenBaseUrlHasQuery() {
        runner.withPropertyValues(APP_KEY, APP_SECRET,
                        "brainid.synchronizer.dingtalk.base-url=https://dingtalk.example?region=cn")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasRootCauseMessage(
                            "baseUrl must be an absolute http or https URL but was "
                                    + "https://dingtalk.example?region=cn");
                });
    }

    @Test
    void failsWhenLanguageIsBlank() {
        runner.withPropertyValues(APP_KEY, APP_SECRET,
                        "brainid.synchronizer.dingtalk.language=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("language must not be blank");
                });
    }

    @Test
    void failsWhenTokenSafetyMarginIsNegative() {
        runner.withPropertyValues(APP_KEY, APP_SECRET,
                        "brainid.synchronizer.dingtalk.token-safety-margin-seconds=-1")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasRootCauseMessage(
                            "tokenSafetyMarginSeconds must not be negative but was -1");
                });
    }

    @Test
    void toStringDoesNotContainAppSecret() {
        DingTalkDirectoryProperties properties = new DingTalkDirectoryProperties(
                "test-app-key", "test-app-secret", 1L, 100,
                "https://oapi.dingtalk.com", "zh_CN", 300L);

        assertThat(properties.toString())
                .doesNotContain("test-app-secret")
                .contains("appSecret=***")
                .contains("test-app-key");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(DingTalkDirectoryProperties.class)
    static class PropertiesConfiguration {
    }
}