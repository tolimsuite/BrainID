package cn.tolim.brainid.communal.storage.impl;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.storage.AbstractStorage;
import cn.tolim.brainid.communal.storage.StorageConfig;
import cn.tolim.brainid.communal.storage.StorageProviderException;
import cn.tolim.brainid.support.i18n.Messages;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.ClientConfig;
import com.qcloud.cos.auth.BasicCOSCredentials;
import com.qcloud.cos.auth.COSCredentials;
import com.qcloud.cos.exception.CosClientException;
import com.qcloud.cos.exception.CosServiceException;
import com.qcloud.cos.http.HttpMethodName;
import com.qcloud.cos.http.HttpProtocol;
import com.qcloud.cos.model.*;
import com.qcloud.cos.region.Region;
import jakarta.validation.constraints.NotEmpty;
import java.io.InputStream;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.time.DateUtils;
import org.jspecify.annotations.NonNull;

@Slf4j
public class TencentCosStorage extends AbstractStorage {
  private final Config tencentConfig;
  private final COSClient cosClient;

  public TencentCosStorage(StorageConfig config) {
    super(config);

    tencentConfig = (Config) this.config.getConfig();
    COSCredentials cred =
        new BasicCOSCredentials(tencentConfig.getSecretId(), tencentConfig.getSecretKey());

    ClientConfig clientConfig = new ClientConfig(new Region(tencentConfig.getRegion()));
    clientConfig.setHttpProtocol(HttpProtocol.https);

    cosClient = new COSClient(cred, clientConfig);
    createBucket();
  }

  private void createBucket() throws StorageProviderException {
    HeadBucketResult headBucketResult =
        cosClient.headBucket(new HeadBucketRequest(tencentConfig.getBucket()));
    if (StringUtils.isEmpty(headBucketResult.getBucketRegion())) {

      String bucket = String.join(tencentConfig.getBucket(), JOINER, tencentConfig.getAppId());
      CreateBucketRequest createBucketRequest = new CreateBucketRequest(bucket);

      createBucketRequest.setCannedAcl(CannedAccessControlList.PublicRead);
      try {
        cosClient.createBucket(createBucketRequest);
      } catch (CosServiceException serverException) {
        log.error(
            Messages.get(
                "log.communal.storage.tencent.create_bucket_server_error",
                serverException.getErrorMessage()),
            serverException);
        throw new StorageProviderException(Messages.get("error.communal.storage.tencent.create_bucket_failed"));
      } catch (CosClientException clientException) {
        log.error(
            Messages.get(
                "log.communal.storage.tencent.create_bucket_client_error",
                clientException.getMessage()),
            clientException);
        throw new StorageProviderException(Messages.get("error.communal.storage.tencent.create_bucket_failed"));
      }
    }
  }

  @Override
  public String upload(@NonNull String fileName, InputStream inputStream)
      throws StorageProviderException {
    try {
      super.upload(fileName, inputStream);
      PutObjectRequest putObjectRequest =
          new PutObjectRequest(
              tencentConfig.getBucket(),
              tencentConfig.getLocation() + SEPARATOR + getFileName(fileName),
              inputStream,
              null);
      cosClient.putObject(putObjectRequest);
      return tencentConfig.getDomain()
          + SEPARATOR
          + URLEncoder.encode(putObjectRequest.getKey(), StandardCharsets.UTF_8)
              .replaceAll("\\+", "%20");
    } catch (Exception e) {
      log.error(Messages.get("log.communal.storage.tencent.upload_error", e.getMessage()), e);
      throw new StorageProviderException(Messages.get("error.communal.storage.tencent.upload_failed"), e);
    }
  }

  @Override
  public String download(String path) throws StorageProviderException {
    try {
      GeneratePresignedUrlRequest req =
          new GeneratePresignedUrlRequest(tencentConfig.getBucket(), path, HttpMethodName.GET);

      req.setExpiration(DateUtils.addSeconds(new Date(), EXPIRY_SECONDS));
      URL url = cosClient.generatePresignedUrl(req);
      return url.toString();
    } catch (Exception e) {
      log.error(Messages.get("log.communal.storage.tencent.download_error", e.getMessage()), e);
      throw new StorageProviderException(Messages.get("error.communal.storage.tencent.download_failed"), e);
    }
  }

  @EqualsAndHashCode(callSuper = true)
  @Data
  public static class Config extends StorageConfig.Config {

    @NotEmpty(message = "{validation.communal.storage.app_id.required}")
    private String appId;

    @NotEmpty(message = "{validation.communal.storage.secret_id.required}")
    private String secretId;

    @JsonPropertyEncrypt
    @NotEmpty(message = "{validation.communal.storage.secret_key.required}")
    private String secretKey;

    @NotEmpty(message = "{validation.communal.storage.region.required}")
    private String region;

    @NotEmpty(message = "{validation.communal.storage.bucket.required}")
    private String bucket;
  }
}
