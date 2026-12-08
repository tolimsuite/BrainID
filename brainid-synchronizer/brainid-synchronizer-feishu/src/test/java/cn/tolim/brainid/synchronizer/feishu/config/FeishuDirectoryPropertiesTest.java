package cn.tolim.brainid.synchronizer.feishu.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class FeishuDirectoryPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void bindsRequiredCredentialsAndDefaults() {
        runner.withPropertyValues(
                        "brainid.synchronizer.feishu.app-id=cli_test_app",
                        "brainid.synchronizer.feishu.app-secret=test-secret")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    FeishuDirectoryProperties properties =
                            context.getBean(FeishuDirectoryProperties.class);
                    assertThat(properties.appId()).isEqualTo("cli_test_app");
                    assertThat(properties.appSecret()).isEqualTo("test-secret");
                    assertThat(properties.departmentId()).isEqualTo("0");
                    assertThat(properties.pageSize()).isEqualTo(50);
                });
    }

    @Test
    void bindsDepartmentAndPageSizeOverrides() {
        runner.withPropertyValues(
                        "brainid.synchronizer.feishu.app-id=cli_test_app",
                        "brainid.synchronizer.feishu.app-secret=test-secret",
                        "brainid.synchronizer.feishu.department-id=od_department_1",
                        "brainid.synchronizer.feishu.page-size=20")
                .run(context -> {
                    FeishuDirectoryProperties properties =
                            context.getBean(FeishuDirectoryProperties.class);
                    assertThat(properties.departmentId()).isEqualTo("od_department_1");
                    assertThat(properties.pageSize()).isEqualTo(20);
                });
    }

    @Test
    void failsWhenCredentialsAreMissing() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Test
    void failsWhenAppIdIsBlank() {
        runner.withPropertyValues(
                        "brainid.synchronizer.feishu.app-id=",
                        "brainid.synchronizer.feishu.app-secret=test-secret")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("appId must not be blank");
                });
    }

    @Test
    void failsWhenAppSecretIsBlank() {
        runner.withPropertyValues(
                        "brainid.synchronizer.feishu.app-id=cli_test_app",
                        "brainid.synchronizer.feishu.app-secret=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("appSecret must not be blank");
                });
    }

    @Test
    void failsWhenDepartmentIdIsBlank() {
        runner.withPropertyValues(
                        "brainid.synchronizer.feishu.app-id=cli_test_app",
                        "brainid.synchronizer.feishu.app-secret=test-secret",
                        "brainid.synchronizer.feishu.department-id=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("departmentId must not be blank");
                });
    }

    @Test
    void failsWhenPageSizeIsBelowOne() {
        runner.withPropertyValues(
                        "brainid.synchronizer.feishu.app-id=cli_test_app",
                        "brainid.synchronizer.feishu.app-secret=test-secret",
                        "brainid.synchronizer.feishu.page-size=0")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("pageSize must be between 1 and 50 but was 0");
                });
    }

    @Test
    void failsWhenPageSizeIsAboveFifty() {
        runner.withPropertyValues(
                        "brainid.synchronizer.feishu.app-id=cli_test_app",
                        "brainid.synchronizer.feishu.app-secret=test-secret",
                        "brainid.synchronizer.feishu.page-size=51")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("pageSize must be between 1 and 50 but was 51");
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(FeishuDirectoryProperties.class)
    static class PropertiesConfiguration {
    }
}