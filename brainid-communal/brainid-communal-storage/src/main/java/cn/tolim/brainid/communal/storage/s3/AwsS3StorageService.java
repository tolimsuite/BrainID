package cn.tolim.brainid.communal.storage.s3;

import cn.tolim.brainid.communal.storage.contract.StorageObject;
import cn.tolim.brainid.communal.storage.contract.StorageService;
import cn.tolim.brainid.communal.storage.contract.StorageUploadRequest;
import cn.tolim.brainid.communal.storage.contract.StorageValidation;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.InputStream;
import java.time.Duration;

public class AwsS3StorageService implements StorageService {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;

    public AwsS3StorageService(S3Client s3Client, S3Presigner s3Presigner) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
    }

    @Override
    public StorageObject upload(StorageUploadRequest request) {
        PutObjectRequest.Builder builder = PutObjectRequest.builder()
                .bucket(request.bucket())
                .key(request.key());
        if (StorageValidation.hasText(request.contentType())) {
            builder.contentType(request.contentType());
        }
        PutObjectResponse response = s3Client.putObject(
                builder.build(),
                RequestBody.fromInputStream(request.content(), request.size()));
        String url = s3Client.utilities()
                .getUrl(GetUrlRequest.builder().bucket(request.bucket()).key(request.key()).build())
                .toString();
        return new StorageObject(
                request.bucket(),
                request.key(),
                url,
                request.contentType(),
                request.size(),
                response.eTag());
    }

    @Override
    public InputStream download(String bucket, String key) {
        StorageValidation.requireLocation(bucket, key);
        ResponseInputStream<GetObjectResponse> response = s3Client.getObject(
                GetObjectRequest.builder().bucket(bucket).key(key).build());
        return response;
    }

    @Override
    public void delete(String bucket, String key) {
        StorageValidation.requireLocation(bucket, key);
        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
    }

    @Override
    public String generatePresignedUrl(String bucket, String key, Duration expiry) {
        StorageValidation.requireLocation(bucket, key);
        StorageValidation.requireExpiry(expiry);
        GetObjectPresignRequest request = GetObjectPresignRequest.builder()
                .signatureDuration(expiry)
                .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(key).build())
                .build();
        return s3Presigner.presignGetObject(request).url().toString();
    }
}
