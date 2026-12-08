package cn.tolim.brainid.synchronizer.dingtalk.config;

import java.time.Clock;
import java.time.Duration;

import cn.tolim.brainid.synchronizer.core.source.DirectorySource;
import cn.tolim.brainid.synchronizer.dingtalk.client.DingTalkDirectoryClient;
import cn.tolim.brainid.synchronizer.dingtalk.client.DingTalkTopTransport;
import cn.tolim.brainid.synchronizer.dingtalk.client.OkHttpsTopTransport;
import cn.tolim.brainid.synchronizer.dingtalk.client.TopDingTalkDirectoryClient;
import cn.tolim.brainid.synchronizer.dingtalk.source.DingTalkDirectorySource;
import cn.tolim.brainid.synchronizer.dingtalk.token.CachingDingTalkTokenSource;
import cn.tolim.brainid.synchronizer.dingtalk.token.DingTalkOAuthTokenClient;
import cn.tolim.brainid.synchronizer.dingtalk.token.DingTalkTokenSource;
import cn.tolim.brainid.synchronizer.dingtalk.token.SdkDingTalkOAuthTokenClient;
import com.aliyun.teaopenapi.models.Config;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DingTalkDirectoryProperties.class)
@ConditionalOnProperty(
        prefix = "brainid.synchronizer.dingtalk", name = "enabled", havingValue = "true",
        matchIfMissing = true)
public class DingTalkDirectoryConfiguration {

    private static final String PROTOCOL = "https";
    private static final String REGION = "central";

    @Bean
    @ConditionalOnMissingBean(com.aliyun.dingtalkoauth2_1_0.Client.class)
    public com.aliyun.dingtalkoauth2_1_0.Client dingTalkDirectoryOAuthClient() throws Exception {
        return new com.aliyun.dingtalkoauth2_1_0.Client(sdkConfig());
    }

    @Bean
    public DingTalkOAuthTokenClient dingTalkOAuthTokenClient(
            com.aliyun.dingtalkoauth2_1_0.Client dingTalkDirectoryOAuthClient,
            DingTalkDirectoryProperties properties) {
        return new SdkDingTalkOAuthTokenClient(
                dingTalkDirectoryOAuthClient,
                properties.appKey(),
                properties.appSecret(),
                Clock.systemUTC());
    }

    @Bean
    public DingTalkTokenSource dingTalkTokenSource(
            DingTalkOAuthTokenClient dingTalkOAuthTokenClient,
            DingTalkDirectoryProperties properties) {
        return new CachingDingTalkTokenSource(
                dingTalkOAuthTokenClient,
                Duration.ofSeconds(properties.tokenSafetyMarginSeconds()),
                Clock.systemUTC());
    }

    @Bean
    public DingTalkTopTransport dingTalkTopTransport() {
        return new OkHttpsTopTransport();
    }

    @Bean
    public DingTalkDirectoryClient dingTalkDirectoryClient(
            DingTalkTopTransport dingTalkTopTransport,
            DingTalkTokenSource dingTalkTokenSource,
            DingTalkDirectoryProperties properties) {
        return new TopDingTalkDirectoryClient(
                dingTalkTopTransport, dingTalkTokenSource, properties.baseUrl());
    }

    @Bean
    public DirectorySource dingTalkDirectorySource(
            DingTalkDirectoryClient dingTalkDirectoryClient,
            DingTalkDirectoryProperties properties) {
        return new DingTalkDirectorySource(
                dingTalkDirectoryClient,
                properties.rootDepartmentId(),
                properties.pageSize(),
                properties.language());
    }

    private static Config sdkConfig() {
        return new Config().setProtocol(PROTOCOL).setRegionId(REGION);
    }
}