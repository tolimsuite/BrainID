package cn.tolim.brainid.authentication.dingtalk.config;

import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationProvider;
import cn.tolim.brainid.authentication.dingtalk.provider.DingTalkAuthenticationProvider;
import cn.tolim.brainid.authentication.dingtalk.provider.DingTalkOAuthClient;
import cn.tolim.brainid.authentication.dingtalk.sdk.SdkDingTalkOAuthClient;
import cn.tolim.brainid.authentication.dingtalk.state.DingTalkAuthorizationStateStore;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import com.aliyun.teaopenapi.models.Config;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DingTalkAuthenticationProperties.class)
public class DingTalkAuthenticationConfiguration {

    private static final String PROTOCOL = "https";
    private static final String REGION = "central";

    @Bean
    public com.aliyun.dingtalkoauth2_1_0.Client dingTalkOAuth2Client() throws Exception {
        return new com.aliyun.dingtalkoauth2_1_0.Client(sdkConfig());
    }

    @Bean
    public com.aliyun.dingtalkcontact_1_0.Client dingTalkContactClient() throws Exception {
        return new com.aliyun.dingtalkcontact_1_0.Client(sdkConfig());
    }

    @Bean
    public DingTalkOAuthClient dingTalkOAuthClient(
            com.aliyun.dingtalkoauth2_1_0.Client oauth2Client,
            com.aliyun.dingtalkcontact_1_0.Client contactClient,
            DingTalkAuthenticationProperties properties) {
        return new SdkDingTalkOAuthClient(oauth2Client, contactClient, properties);
    }

    @Bean
    public DingTalkAuthorizationStateStore dingTalkAuthorizationStateStore(
            Cache cache, CryptoFacade cryptoFacade, DingTalkAuthenticationProperties properties) {
        return new DingTalkAuthorizationStateStore(
                cache, cryptoFacade.digests(), cryptoFacade.randomTokens(), properties.stateTtl());
    }

    @Bean
    public ExternalAuthenticationProvider dingTalkAuthenticationProvider(
            DingTalkAuthenticationProperties properties, DingTalkOAuthClient oauthClient) {
        return new DingTalkAuthenticationProvider(properties, oauthClient);
    }

    private static Config sdkConfig() {
        return new Config().setProtocol(PROTOCOL).setRegionId(REGION);
    }
}