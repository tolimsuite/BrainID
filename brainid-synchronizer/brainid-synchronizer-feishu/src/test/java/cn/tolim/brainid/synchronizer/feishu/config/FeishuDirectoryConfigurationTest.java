package cn.tolim.brainid.synchronizer.feishu.config;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.synchronizer.core.source.DirectorySource;
import cn.tolim.brainid.synchronizer.feishu.client.FeishuDirectoryClient;
import com.lark.oapi.Client;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class FeishuDirectoryConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(FeishuDirectoryConfiguration.class);

    @Test
    void exposesSdkClientDirectoryClientAndSource() {
        runner.withPropertyValues(
                        "brainid.synchronizer.feishu.app-id=cli_test_app",
                        "brainid.synchronizer.feishu.app-secret=test-secret")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(Client.class);
                    assertThat(context).hasSingleBean(FeishuDirectoryClient.class);
                    DirectorySource source =
                            context.getBean("feishuDirectorySource", DirectorySource.class);
                    assertThat(source.provider()).isEqualTo("feishu");
                });
    }

    @Test
    void failsWhenCredentialsAreMissing() {
        runner.run(context -> assertThat(context).hasFailed());
    }
}