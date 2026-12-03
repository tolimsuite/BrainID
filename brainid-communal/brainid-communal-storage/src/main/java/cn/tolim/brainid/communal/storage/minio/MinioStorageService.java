package cn.tolim.brainid.communal.storage.minio;

import cn.tolim.brainid.communal.storage.config.StorageProperties;
import cn.tolim.brainid.communal.storage.contract.*;
import io.minio.*;
import io.minio.errors.MinioException;

import java.io.InputStream;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

public class MinioStorageService implements StorageService {

    private final MinioClient minioClient;
    private final StorageProperties properties;

    public MinioStorageService(MinioClient minioClient, StorageProperties properties) {
        this.minioClient = minioClient;
        this.properties = properties;
    }

    @Override
    public StorageObject upload(StorageUploadRequest request) {
        try {
            PutObjectArgs.Builder builder = PutObjectArgs.builder()
                    .bucket(request.bucket())
                    .object(request.key())
                    .stream(request.content(), request.size(), -1L);
            if (StorageValidation.hasText(request.contentType())) {
                builder.contentType(request.contentType());
            }
            ObjectWriteResponse response = minioClient.putObject(builder.build());
            return new StorageObject(
                    request.bucket(),
                    request.key(),
                    StorageObjectUrls.pathStyle(properties.getEndpoint(), request.bucket(), request.key()),
                    request.contentType(),
                    request.size(),
                    response.etag());
        } catch (MinioException exception) {
            throw new StorageException(
                    "MinIO upload failed for bucket " + request.bucket() + ", key " + request.key(),
                    exception);
        }
    }

    @Override
    public InputStream download(String bucket, String key) {
        StorageValidation.requireLocation(bucket, key);
        try {
            return minioClient.getObject(GetObjectArgs.builder().bucket(bucket).object(key).build());
        } catch (MinioException exception) {
            throw new StorageException(
                    "MinIO download failed for bucket " + bucket + ", key " + key,
                    exception);
        }
    }

    @Override
    public void delete(String bucket, String key) {
        StorageValidation.requireLocation(bucket, key);
        try {
            minioClient.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(key).build());
        } catch (MinioException exception) {
            throw new StorageException(
                    "MinIO delete failed for bucket " + bucket + ", key " + key,
                    exception);
        }
    }

    @Override
    public String generatePresignedUrl(String bucket, String key, Duration expiry) {
        StorageValidation.requireLocation(bucket, key);
        StorageValidation.requireExpiry(expiry);
        try {
            return minioClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Http.Method.GET)
                    .bucket(bucket)
                    .object(key)
                    .expiry((int) expiry.getSeconds(), TimeUnit.SECONDS)
                    .build());
        } catch (MinioException exception) {
            throw new StorageException(
                    "MinIO presign failed for bucket " + bucket + ", key " + key,
                    exception);
        }
    }
}
