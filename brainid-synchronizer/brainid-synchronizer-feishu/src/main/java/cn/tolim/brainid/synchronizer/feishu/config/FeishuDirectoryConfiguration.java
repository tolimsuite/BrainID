package cn.tolim.brainid.synchronizer.feishu.config;

import cn.tolim.brainid.synchronizer.core.source.DirectorySource;
import cn.tolim.brainid.synchronizer.feishu.client.FeishuDirectoryClient;
import cn.tolim.brainid.synchronizer.feishu.client.SdkFeishuDirectoryClient;
import cn.tolim.brainid.synchronizer.feishu.source.FeishuDirectorySource;
import com.lark.oapi.Client;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FeishuDirectoryProperties.class)
public class FeishuDirectoryConfiguration {

    @Bean
    Client feishuDirectorySdkClient(FeishuDirectoryProperties properties) {
        return Client.newBuilder(properties.appId(), properties.appSecret()).build();
    }

    @Bean
    FeishuDirectoryClient feishuDirectoryClient(
            Client feishuDirectorySdkClient, FeishuDirectoryProperties properties) {
        return new SdkFeishuDirectoryClient(feishuDirectorySdkClient, properties.pageSize());
    }

    @Bean
    public DirectorySource feishuDirectorySource(
            FeishuDirectoryClient feishuDirectoryClient, FeishuDirectoryProperties properties) {
        return new FeishuDirectorySource(feishuDirectoryClient, properties.departmentId());
    }
}