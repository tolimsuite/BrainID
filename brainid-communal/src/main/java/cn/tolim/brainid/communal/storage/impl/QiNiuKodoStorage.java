package cn.tolim.brainid.communal.storage.impl;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.storage.AbstractStorage;
import cn.tolim.brainid.communal.storage.StorageConfig;
import cn.tolim.brainid.communal.storage.StorageProviderException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import com.qiniu.common.QiniuException;
import com.qiniu.http.Response;
import com.qiniu.storage.Configuration;
import com.qiniu.storage.DownloadUrl;
import com.qiniu.storage.Region;
import com.qiniu.storage.UploadManager;
import com.qiniu.storage.model.DefaultPutRet;
import com.qiniu.util.Auth;
import jakarta.validation.constraints.NotEmpty;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;

@Slf4j
public class QiNiuKodoStorage extends AbstractStorage {

  private final UploadManager uploadManager;
  private final Config qiNiuConfig;

  public QiNiuKodoStorage(StorageConfig config) {
    super(config);
    qiNiuConfig = (Config) this.config.getConfig();
    Configuration cfg = new Configuration(Region.createWithRegionId("z0"));
    uploadManager = new UploadManager(cfg);
  }

  @Override
  public String upload(@NonNull String fileName, InputStream inputStream)
      throws StorageProviderException {
    try {
      super.upload(fileName, inputStream);
      Auth auth = Auth.create(qiNiuConfig.getAccessKey(), qiNiuConfig.getSecretKey());
      String upToken = auth.uploadToken(qiNiuConfig.getBucket());
      Response response =
          uploadManager.put(
              inputStream,
              qiNiuConfig.getLocation() + SEPARATOR + getFileName(fileName),
              upToken,
              null,
              null);

      DefaultPutRet putRet = JsonUtils.readValue(response.bodyString(), DefaultPutRet.class);
      log.info(Messages.get("log.communal.storage.qiniu.upload_response", putRet));
      return qiNiuConfig.getDomain()
          + SEPARATOR
          + URLEncoder.encode(putRet.key, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
    } catch (QiniuException ex) {
      log.error(Messages.get("log.communal.storage.qiniu.upload_failed", ex.getMessage()));
      throw new StorageProviderException(Messages.get("error.communal.storage.qiniu.upload_failed"), ex);
    } catch (Exception e) {
      throw new StorageProviderException(Messages.get("error.communal.storage.qiniu.upload_failed"), e);
    }
  }

  @Override
  public String download(String path) throws StorageProviderException {
    try {
      super.download(path);
      DownloadUrl url =
          new DownloadUrl(qiNiuConfig.getDomain(), getUrlSecure(qiNiuConfig.getDomain()), path);
      Auth auth = Auth.create(qiNiuConfig.getAccessKey(), qiNiuConfig.getSecretKey());

      return url.buildURL(auth, EXPIRY_SECONDS);
    } catch (QiniuException ex) {
      Response r = ex.response;
      log.error(Messages.get("log.communal.storage.qiniu.download_failed_response", r.toString()));
      try {
        log.error(Messages.get("log.communal.storage.qiniu.download_failed_body", r.bodyString()));
      } catch (QiniuException ex2) {

      }
      throw new StorageProviderException(Messages.get("error.communal.storage.qiniu.download_failed"), ex);
    } catch (Exception e) {
      throw new StorageProviderException(Messages.get("error.communal.storage.qiniu.download_failed"), e);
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

    @NotEmpty(message = "{validation.communal.storage.bucket.required}")
    private String bucket;
  }
}
