package cn.tolim.brainid.communal.storage.impl;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.storage.AbstractStorage;
import cn.tolim.brainid.communal.storage.StorageConfig;
import cn.tolim.brainid.communal.storage.StorageProviderException;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.validation.constraints.NotEmpty;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.hibernate.validator.constraints.URL;
import org.jspecify.annotations.NonNull;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

@Slf4j
public class S3Storage extends AbstractStorage {

  private final S3Client s3Client;

  private final S3Presigner s3Presigner;

  private final Config s3Config;

  public S3Storage(StorageConfig config) {
    super(config);

    this.s3Config = (Config) this.config.getConfig();
    this.s3Client = getS3Client();
    this.s3Presigner = getS3Presigner();
    createBucket();
  }

  private S3Client getS3Client() {
    return S3Client.builder()
        .serviceConfiguration(b -> b.checksumValidationEnabled(false))
        .credentialsProvider(
            StaticCredentialsProvider.create(
                AwsBasicCredentials.create(
                    s3Config.getAccessKeyId(), s3Config.getSecretAccessKey())))
        .region(getRegion())
        .endpointOverride(URI.create(s3Config.getEndpoint()))
        .build();
  }

  private S3Presigner getS3Presigner() {
    return S3Presigner.builder()
        .region(getRegion())
        .endpointOverride(URI.create(s3Config.getEndpoint()))
        .credentialsProvider(
            StaticCredentialsProvider.create(
                AwsBasicCredentials.create(
                    s3Config.getAccessKeyId(), s3Config.getSecretAccessKey())))
        .build();
  }

  protected void createBucket() {
    try {

      HeadBucketRequest bucketRequestWait =
          HeadBucketRequest.builder().bucket(this.s3Config.getBucket()).build();
      s3Client.headBucket(bucketRequestWait);
    } catch (S3Exception se) {
      if (se.statusCode() == 404) {

        CreateBucketRequest bucketRequest =
            CreateBucketRequest.builder().bucket(this.s3Config.getBucket()).build();
        this.s3Client.createBucket(bucketRequest);
      } else {
        log.error(Messages.get("log.communal.storage.s3.bucket_check_failed", se.getMessage()), se);
        throw se;
      }
    } catch (Exception e) {
      log.error(Messages.get("log.communal.storage.s3.create_bucket_failed", e.getMessage()), e);
      throw new StorageProviderException(Messages.get("error.communal.storage.create_bucket_failed"), e);
    }
  }

  @Override
  public String upload(@NonNull String fileName, InputStream inputStream)
      throws StorageProviderException {
    try {
      String key = s3Config.getLocation() + SEPARATOR + getFileName(fileName);
      PutObjectRequest putOb =
          PutObjectRequest.builder().bucket(s3Config.getBucket()).key(key).build();
      this.s3Client.putObject(putOb, RequestBody.fromBytes(inputStream.readAllBytes()));
      return this.s3Config.getDomain()
          + SEPARATOR
          + URLEncoder.encode(key, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
    } catch (Exception e) {
      log.error(
          Messages.get(
              "log.communal.storage.s3.upload_failed",
              this.config.getProvider(),
              e.getMessage()),
          e);
      throw new StorageProviderException(Messages.get("error.communal.storage.upload_failed"), e);
    }
  }

  @Override
  public String download(String path) throws StorageProviderException {
    try {
      GetObjectRequest getObjectRequest =
          GetObjectRequest.builder().bucket(this.s3Config.getBucket()).key(path).build();
      GetObjectPresignRequest getObjectPresignRequest =
          GetObjectPresignRequest.builder()
              .signatureDuration(Duration.ofSeconds(EXPIRY_SECONDS))
              .getObjectRequest(getObjectRequest)
              .build();
      PresignedGetObjectRequest presignedGetObjectRequest =
          s3Presigner.presignGetObject(getObjectPresignRequest);
      String downloadUrl = presignedGetObjectRequest.url().toString();
      return downloadUrl.replace(this.s3Config.getEndpoint(), this.s3Config.getDomain());
    } catch (Exception e) {
      log.error(
          Messages.get(
              "log.communal.storage.s3.download_failed",
              this.config.getProvider(),
              e.getMessage()),
          e);
      throw new StorageProviderException(Messages.get("error.communal.storage.download_failed"), e);
    }
  }

  private Region getRegion() {
    if (StringUtils.isNotBlank(s3Config.getRegion())) {
      return Region.of(s3Config.getRegion());
    }
    return Region.AWS_GLOBAL;
  }

  @EqualsAndHashCode(callSuper = true)
  @Data
  public static class Config extends StorageConfig.Config {

    @NotEmpty(message = "{validation.communal.storage.access_key_id.required}")
    private String accessKeyId;

    @JsonPropertyEncrypt
    @NotEmpty(message = "{validation.communal.storage.secret_access_key.required}")
    private String secretAccessKey;

    @URL(message = "{validation.communal.storage.endpoint.invalid}", regexp = URL_REGEXP)
    @NotEmpty(message = "{validation.communal.storage.endpoint.required}")
    private String endpoint;

    @NotEmpty(message = "{validation.communal.storage.bucket.required}")
    private String bucket;

    private String region;
  }
}
