package cn.tolim.brainid.communal.storage.config;

import cn.tolim.brainid.communal.storage.contract.StorageType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StoragePropertiesTest {

    private static StorageProperties validOssProperties() {
        StorageProperties properties = baseProperties();
        properties.setType(StorageType.OSS);
        properties.setEndpoint("https://oss-cn-hangzhou.aliyuncs.com");
        return properties;
    }

    private static StorageProperties baseProperties() {
        StorageProperties properties = new StorageProperties();
        properties.setAccessKey("access-key");
        properties.setSecretKey("secret-key");
        properties.setBucket("bucket");
        return properties;
    }

    @Test
    void rejectsMissingType() {
        StorageProperties properties = baseProperties();

        assertThatThrownBy(properties::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("brainid.storage.type must be one of OSS, MINIO, S3");
    }

    @Test
    void rejectsMissingAccessKey() {
        StorageProperties properties = validOssProperties();
        properties.setAccessKey(" ");

        assertThatThrownBy(properties::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("brainid.storage.access-key must be set");
    }

    @Test
    void rejectsMissingOssEndpoint() {
        StorageProperties properties = validOssProperties();
        properties.setEndpoint(null);

        assertThatThrownBy(properties::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("brainid.storage.endpoint must be set");
    }

    @Test
    void rejectsMissingS3Region() {
        StorageProperties properties = baseProperties();
        properties.setType(StorageType.S3);

        assertThatThrownBy(properties::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("brainid.storage.region must be set");
    }

    @Test
    void acceptsS3WithoutEndpoint() {
        StorageProperties properties = baseProperties();
        properties.setType(StorageType.S3);
        properties.setRegion("us-east-1");

        assertThatCode(properties::validate).doesNotThrowAnyException();
    }

    @Test
    void acceptsMinioWithoutRegion() {
        StorageProperties properties = validOssProperties();
        properties.setType(StorageType.MINIO);

        assertThatCode(properties::validate).doesNotThrowAnyException();
    }
}
