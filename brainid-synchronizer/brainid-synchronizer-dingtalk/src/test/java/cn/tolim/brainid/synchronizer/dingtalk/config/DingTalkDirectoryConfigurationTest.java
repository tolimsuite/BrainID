package cn.tolim.brainid.synchronizer.dingtalk.config;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.synchronizer.core.source.DirectorySource;
import cn.tolim.brainid.synchronizer.dingtalk.client.DingTalkDirectoryClient;
import cn.tolim.brainid.synchronizer.dingtalk.client.DingTalkTopTransport;
import cn.tolim.brainid.synchronizer.dingtalk.token.DingTalkOAuthTokenClient;
import cn.tolim.brainid.synchronizer.dingtalk.token.DingTalkTokenSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class DingTalkDirectoryConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(DingTalkDirectoryConfiguration.class);

    @Test
    void exposesOAuthClientTokenSourceTransportClientAndSource() {
        runner.withPropertyValues(
                        "brainid.synchronizer.dingtalk.enabled=true",
                        "brainid.synchronizer.dingtalk.app-key=test-app-key",
                        "brainid.synchronizer.dingtalk.app-secret=test-app-secret")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(com.aliyun.dingtalkoauth2_1_0.Client.class);
                    assertThat(context).hasSingleBean(DingTalkOAuthTokenClient.class);
                    assertThat(context).hasSingleBean(DingTalkTokenSource.class);
                    assertThat(context).hasSingleBean(DingTalkTopTransport.class);
                    assertThat(context).hasSingleBean(DingTalkDirectoryClient.class);
                    DirectorySource source =
                            context.getBean("dingTalkDirectorySource", DirectorySource.class);
                    assertThat(source.provider()).isEqualTo("dingtalk");
                });
    }

    @Test
    void isDisabledByProperty() {
        runner.withPropertyValues("brainid.synchronizer.dingtalk.enabled=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(DingTalkDirectoryProperties.class);
                    assertThat(context).doesNotHaveBean(DirectorySource.class);
                    assertThat(context).doesNotHaveBean(DingTalkDirectoryClient.class);
                });
    }

    @Test
    void failsWhenCredentialsAreMissing() {
        runner.run(context -> assertThat(context).hasFailed());
    }
}