package cn.tolim.brainid.communal.storage.config;

import cn.tolim.brainid.communal.storage.contract.StorageType;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

@ConfigurationProperties(prefix = "brainid.storage")
public class StorageProperties implements InitializingBean {

    private StorageType type;
    private String endpoint;
    private String accessKey;
    private String secretKey;
    private String bucket;
    private String region;
    private boolean pathStyleAccess;

    private static void requireProperty(String value, String propertyName) {
        if (!hasText(value)) {
            throw new IllegalStateException(propertyName + " must be set");
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    @Override
    public void afterPropertiesSet() {
        validate();
    }

    public void validate() {
        if (type == null) {
            throw new IllegalStateException("brainid.storage.type must be one of OSS, MINIO, S3");
        }
        requireProperty(accessKey, "brainid.storage.access-key");
        requireProperty(secretKey, "brainid.storage.secret-key");
        requireProperty(bucket, "brainid.storage.bucket");

        if (type == StorageType.S3) {
            requireProperty(region, "brainid.storage.region");
            if (hasText(endpoint)) {
                validateEndpoint();
            }
        } else {
            requireProperty(endpoint, "brainid.storage.endpoint");
            validateEndpoint();
        }
    }

    private void validateEndpoint() {
        URI uri;
        try {
            uri = URI.create(endpoint);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("brainid.storage.endpoint must be a valid URI: " + endpoint, exception);
        }
        if (uri.getScheme() == null || uri.getHost() == null) {
            throw new IllegalStateException("brainid.storage.endpoint must include a scheme and host: " + endpoint);
        }
    }

    public StorageType getType() {
        return type;
    }

    public void setType(StorageType type) {
        this.type = type;
    }


    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getAccessKey() {
        return accessKey;
    }

    public void setAccessKey(String accessKey) {
        this.accessKey = accessKey;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public String getBucket() {
        return bucket;
    }

    public void setBucket(String bucket) {
        this.bucket = bucket;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public boolean isPathStyleAccess() {
        return pathStyleAccess;
    }

    public void setPathStyleAccess(boolean pathStyleAccess) {
        this.pathStyleAccess = pathStyleAccess;
    }
}
