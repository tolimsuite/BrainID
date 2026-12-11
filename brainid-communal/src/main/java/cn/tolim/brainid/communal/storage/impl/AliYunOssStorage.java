package cn.tolim.brainid.communal.storage.impl;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.storage.AbstractStorage;
import cn.tolim.brainid.communal.storage.StorageConfig;
import cn.tolim.brainid.communal.storage.StorageProviderException;
import cn.tolim.brainid.support.i18n.Messages;
import com.aliyun.oss.HttpMethod;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.CreateBucketRequest;
import com.aliyun.oss.model.GeneratePresignedUrlRequest;
import com.aliyun.oss.model.PutObjectRequest;
import jakarta.validation.constraints.NotEmpty;
import java.io.InputStream;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.time.DateUtils;
import org.jspecify.annotations.NonNull;

@Slf4j
public class AliYunOssStorage extends AbstractStorage {

  private final Config aliYunConfig;
  private final OSS ossClient;

  public AliYunOssStorage(StorageConfig config) {
    super(config);
    aliYunConfig = (Config) config.getConfig();

    ossClient =
        new OSSClientBuilder()
            .build(
                aliYunConfig.getEndpoint(),
                aliYunConfig.getAccessKeyId(),
                aliYunConfig.getAccessKeySecret());
    createBucket();
  }

  private void createBucket() {

    boolean exists = ossClient.doesBucketExist(aliYunConfig.getBucket());
    if (!exists) {

      CreateBucketRequest createBucketRequest = new CreateBucketRequest(aliYunConfig.getBucket());

      ossClient.createBucket(createBucketRequest);
    }
  }

  @Override
  public String upload(@NonNull String fileName, InputStream inputStream)
      throws StorageProviderException {
    try {
      super.upload(fileName, inputStream);
      String key = aliYunConfig.getLocation() + SEPARATOR + getFileName(fileName);

      PutObjectRequest putObjectRequest =
          new PutObjectRequest(aliYunConfig.getBucket(), key, inputStream);

      ossClient.putObject(putObjectRequest);

      return aliYunConfig.getDomain()
          + SEPARATOR
          + aliYunConfig.getBucket()
          + SEPARATOR
          + URLEncoder.encode(key, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
    } catch (Exception e) {
      log.error(Messages.get("log.communal.storage.aliyun.upload_error", e.getMessage()), e);
      throw new StorageProviderException(Messages.get("error.communal.storage.aliyun.upload_failed"), e);
    }
  }

  @Override
  public String download(String path) throws StorageProviderException {
    super.download(path);
    GeneratePresignedUrlRequest request =
        new GeneratePresignedUrlRequest(aliYunConfig.getBucket(), path, HttpMethod.GET);
    request.setExpiration(DateUtils.addSeconds(new Date(), EXPIRY_SECONDS));
    URL url = ossClient.generatePresignedUrl(request);
    return url.toString();
  }

  @EqualsAndHashCode(callSuper = true)
  @Data
  public static class Config extends StorageConfig.Config {

    @NotEmpty(message = "{validation.communal.storage.access_key_id.required}")
    private String accessKeyId;

    @JsonPropertyEncrypt
    @NotEmpty(message = "{validation.communal.storage.access_key_secret.required}")
    private String accessKeySecret;

    @org.hibernate.validator.constraints.URL(
        message = "{validation.communal.storage.endpoint.invalid}",
        regexp = URL_REGEXP)
    @NotEmpty(message = "{validation.communal.storage.endpoint.required}")
    private String endpoint;

    @NotEmpty(message = "{validation.communal.storage.bucket.required}")
    private String bucket;
  }
}
