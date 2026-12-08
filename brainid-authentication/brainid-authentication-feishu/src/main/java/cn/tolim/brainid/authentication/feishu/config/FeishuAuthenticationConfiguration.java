package cn.tolim.brainid.authentication.feishu.config;

import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationProvider;
import cn.tolim.brainid.authentication.feishu.provider.FeishuAuthenticationProvider;
import cn.tolim.brainid.authentication.feishu.provider.FeishuOAuthClient;
import cn.tolim.brainid.authentication.feishu.sdk.SdkFeishuOAuthClient;
import cn.tolim.brainid.authentication.feishu.state.FeishuAuthorizationStateStore;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import com.lark.oapi.Client;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FeishuAuthenticationProperties.class)
public class FeishuAuthenticationConfiguration {

    @Bean
    public Client feishuClient(FeishuAuthenticationProperties properties) {
        return Client.newBuilder(properties.appId(), properties.appSecret()).build();
    }

    @Bean
    FeishuOAuthClient feishuOAuthClient(Client feishuClient) {
        return new SdkFeishuOAuthClient(feishuClient);
    }

    @Bean
    public FeishuAuthorizationStateStore feishuAuthorizationStateStore(
            Cache cache, CryptoFacade cryptoFacade, FeishuAuthenticationProperties properties) {
        return new FeishuAuthorizationStateStore(
                cache, cryptoFacade.digests(), cryptoFacade.randomTokens(), properties.stateTtl());
    }

    @Bean
    public ExternalAuthenticationProvider feishuAuthenticationProvider(
            FeishuAuthenticationProperties properties, FeishuOAuthClient feishuOAuthClient) {
        return new FeishuAuthenticationProvider(properties, feishuOAuthClient);
    }
}