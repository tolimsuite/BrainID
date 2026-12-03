package cn.tolim.brainid.communal.storage.oss;

import cn.tolim.brainid.communal.storage.config.StorageProperties;
import cn.tolim.brainid.communal.storage.contract.*;
import com.aliyun.oss.HttpMethod;
import com.aliyun.oss.OSS;
import com.aliyun.oss.model.GeneratePresignedUrlRequest;
import com.aliyun.oss.model.OSSObject;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.PutObjectResult;

import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

public class AliyunOssStorageService implements StorageService {

    private final OSS ossClient;
    private final StorageProperties properties;

    public AliyunOssStorageService(OSS ossClient, StorageProperties properties) {
        this.ossClient = ossClient;
        this.properties = properties;
    }

    @Override
    public StorageObject upload(StorageUploadRequest request) {
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(request.size());
        if (StorageValidation.hasText(request.contentType())) {
            metadata.setContentType(request.contentType());
        }
        PutObjectResult result = ossClient.putObject(
                request.bucket(),
                request.key(),
                request.content(),
                metadata);
        return new StorageObject(
                request.bucket(),
                request.key(),
                StorageObjectUrls.virtualHosted(properties.getEndpoint(), request.bucket(), request.key()),
                request.contentType(),
                request.size(),
                result.getETag());
    }

    @Override
    public InputStream download(String bucket, String key) {
        StorageValidation.requireLocation(bucket, key);
        OSSObject object = ossClient.getObject(bucket, key);
        return object.getObjectContent();
    }

    @Override
    public void delete(String bucket, String key) {
        StorageValidation.requireLocation(bucket, key);
        ossClient.deleteObject(bucket, key);
    }

    @Override
    public String generatePresignedUrl(String bucket, String key, Duration expiry) {
        StorageValidation.requireLocation(bucket, key);
        StorageValidation.requireExpiry(expiry);
        GeneratePresignedUrlRequest request = new GeneratePresignedUrlRequest(bucket, key, HttpMethod.GET);
        request.setExpiration(Date.from(Instant.now().plus(expiry)));
        return ossClient.generatePresignedUrl(request).toString();
    }
}
