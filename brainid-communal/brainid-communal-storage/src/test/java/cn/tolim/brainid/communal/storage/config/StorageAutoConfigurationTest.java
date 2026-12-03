package cn.tolim.brainid.communal.storage.config;

import cn.tolim.brainid.communal.storage.contract.StorageService;
import cn.tolim.brainid.communal.storage.minio.MinioStorageService;
import cn.tolim.brainid.communal.storage.oss.AliyunOssStorageService;
import cn.tolim.brainid.communal.storage.s3.AwsS3StorageService;
import com.aliyun.oss.OSS;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class StorageAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(StorageAutoConfiguration.class));

    private static String[] ossProperties() {
        return new String[]{
                "brainid.storage.type=OSS",
                "brainid.storage.endpoint=https://oss-cn-hangzhou.aliyuncs.com",
                "brainid.storage.access-key=access-key",
                "brainid.storage.secret-key=secret-key",
                "brainid.storage.bucket=bucket"
        };
    }

    @Test
    void selectsAliyunOssImplementation() {
        contextRunner
                .withPropertyValues(ossProperties())
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(StorageService.class);
                    assertThat(context.getBean(StorageService.class)).isInstanceOf(AliyunOssStorageService.class);
                });
    }

    @Test
    void selectsMinioImplementation() {
        contextRunner
                .withPropertyValues(
                        "brainid.storage.type=MINIO",
                        "brainid.storage.endpoint=http://localhost:9000",
                        "brainid.storage.access-key=access-key",
                        "brainid.storage.secret-key=secret-key",
                        "brainid.storage.bucket=bucket")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(StorageService.class);
                    assertThat(context.getBean(StorageService.class)).isInstanceOf(MinioStorageService.class);
                });
    }

    @Test
    void selectsAwsS3Implementation() {
        contextRunner
                .withPropertyValues(
                        "brainid.storage.type=S3",
                        "brainid.storage.region=us-east-1",
                        "brainid.storage.access-key=access-key",
                        "brainid.storage.secret-key=secret-key",
                        "brainid.storage.bucket=bucket",
                        "brainid.storage.path-style-access=true")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(StorageService.class);
                    assertThat(context.getBean(StorageService.class)).isInstanceOf(AwsS3StorageService.class);
                });
    }

    @Test
    void registersStoragePropertiesWithoutEnabledFlag() {
        contextRunner
                .withPropertyValues(ossProperties())
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(StorageProperties.class);
                });
    }

    @Test
    void failsWhenTypeIsMissing() {
        contextRunner
                .withPropertyValues(
                        "brainid.storage.access-key=access-key",
                        "brainid.storage.secret-key=secret-key",
                        "brainid.storage.bucket=bucket")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("brainid.storage.type must be one of OSS, MINIO, S3");
                });
    }

    @Test
    void failsWhenRequiredBackendPropertyIsMissing() {
        contextRunner
                .withPropertyValues(
                        "brainid.storage.type=OSS",
                        "brainid.storage.endpoint=https://oss-cn-hangzhou.aliyuncs.com",
                        "brainid.storage.secret-key=secret-key",
                        "brainid.storage.bucket=bucket")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("brainid.storage.access-key must be set");
                });
    }

    @Test
    void backsOffWhenCustomStorageServiceExists() {
        contextRunner
                .withUserConfiguration(CustomStorageConfiguration.class)
                .withPropertyValues(ossProperties())
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(StorageService.class);
                    assertThat(context).hasBean("customStorageService");
                    assertThat(context).doesNotHaveBean("storageService");
                });
    }

    @Test
    void createsOnlyTheSelectedStorageService() {
        contextRunner
                .withPropertyValues(ossProperties())
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(StorageService.class);
                    assertThat(context).doesNotHaveBean(OSS.class);
                    assertThat(context).doesNotHaveBean("aliyunOssClient");
                });
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomStorageConfiguration {

        @Bean
        StorageService customStorageService() {
            return mock(StorageService.class);
        }
    }
}
