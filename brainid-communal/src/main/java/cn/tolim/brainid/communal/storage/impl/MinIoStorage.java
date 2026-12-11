package cn.tolim.brainid.communal.storage.impl;

import cn.tolim.brainid.communal.enums.ViewContentType;
import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.storage.AbstractStorage;
import cn.tolim.brainid.communal.storage.StorageConfig;
import cn.tolim.brainid.communal.storage.StorageProviderException;
import cn.tolim.brainid.communal.storage.UploadException;
import cn.tolim.brainid.support.i18n.Messages;
import io.minio.*;
import io.minio.errors.*;
import io.minio.Http.Method;
import jakarta.validation.constraints.NotEmpty;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.validator.constraints.URL;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpHeaders;
import org.springframework.util.MimeTypeUtils;

@Slf4j
public class MinIoStorage extends AbstractStorage {

  private final MinioClient minioClient;
  private final Config minioConfig;

  public MinIoStorage(StorageConfig config) {
    super(config);
    try {
      minioConfig = (Config) this.config.getConfig();
      this.minioClient =
          MinioClient.builder()
              .endpoint(minioConfig.getEndpoint())
              .credentials(minioConfig.getAccessKey(), minioConfig.getSecretKey())
              .build();
      createBucket(this.minioClient, minioConfig);
    } catch (Exception e) {
      log.error(Messages.get("log.communal.storage.minio.create_bucket_failed", e.getMessage()), e);
      throw new StorageProviderException(Messages.get("error.communal.storage.create_bucket_failed"), e);
    }
  }

  private void createBucket(MinioClient minioClient, Config minioConfig)
      throws MinioException,
          ServerException,
          InsufficientDataException,
          ErrorResponseException,
          IOException,
          NoSuchAlgorithmException,
          InvalidKeyException,
          InvalidResponseException,
          XmlParserException,
          InternalException {
    boolean found =
        minioClient.bucketExists(
            BucketExistsArgs.builder().bucket(minioConfig.getBucket()).build());
    if (!found) {
      log.warn(Messages.get("log.communal.storage.minio.bucket_missing", minioConfig.getBucket()));
      minioClient.makeBucket(MakeBucketArgs.builder().bucket(minioConfig.getBucket()).build());
    }
  }

  @Override
  public String upload(@NonNull String fileName, InputStream inputStream)
      throws StorageProviderException {
    try {
      super.upload(fileName, inputStream);
      String key = this.minioConfig.getLocation() + SEPARATOR + getFileName(fileName);
      this.minioClient.putObject(
          PutObjectArgs.builder()
              .bucket(this.minioConfig.getBucket())
              .object(key)
              .contentType(ViewContentType.getContentType(key))
              .stream(inputStream, -1L, 5L * 1024 * 1024)
              .build());
      return this.minioConfig.getDomain()
          + SEPARATOR
          + this.minioConfig.getBucket()
          + SEPARATOR
          + URLEncoder.encode(key, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
    } catch (Exception e) {
      log.error(Messages.get("log.communal.storage.minio.upload_failed", e.getMessage()), e);
      throw new UploadException(e);
    }
  }

  @Override
  public String download(String path) throws StorageProviderException {
    try {
      super.download(path);
      Map<String, String> headers = new HashMap<>(16);
      headers.put(HttpHeaders.CONTENT_TYPE, MimeTypeUtils.APPLICATION_OCTET_STREAM_VALUE);
      String downloadUrl =
          this.minioClient.getPresignedObjectUrl(
              GetPresignedObjectUrlArgs.builder()
                  .bucket(minioConfig.getBucket())
                  .object(path)
                  .method(Method.GET)
                  .expiry(EXPIRY_SECONDS)
                  .extraQueryParams(headers)
                  .build());
      return downloadUrl.replace(minioConfig.getEndpoint(), minioConfig.getDomain());
    } catch (Exception e) {
      log.error(Messages.get("log.communal.storage.minio.download_failed", e.getMessage()), e);
      throw new StorageProviderException(Messages.get("error.communal.storage.minio.download_failed"), e);
    }
  }

  @EqualsAndHashCode(callSuper = true)
  @Data
  public static class Config extends StorageConfig.Config {

    @NotEmpty(message = "{validation.communal.storage.access_key.required}")
    private String accessKey;

    @JsonPropertyEncrypt
    @NotEmpty(message = "{validation.communal.storage.secret_key.required}")
    private String secretKey;

    @URL(message = "{validation.communal.storage.endpoint.invalid}", regexp = URL_REGEXP)
    @NotEmpty(message = "{validation.communal.storage.endpoint.required}")
    private String endpoint;

    @NotEmpty(message = "{validation.communal.storage.bucket.required}")
    private String bucket;
  }
}
