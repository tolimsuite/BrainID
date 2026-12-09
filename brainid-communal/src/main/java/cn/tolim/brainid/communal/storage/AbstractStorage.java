package cn.tolim.brainid.communal.storage;

import java.io.InputStream;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;

public class AbstractStorage implements Storage {
  protected StorageConfig config;
  public static final String SEPARATOR = "/";
  public static final String JOINER = "-";
  public static final int EXPIRY_SECONDS = 3600;

  public static final String URL_REGEXP = "^https?://[\\w.-]+(:\\d+)?$";

  public AbstractStorage(StorageConfig config) {
    this.config = config;
  }

  public boolean getUrlSecure(String url) {
    return "https:".equals(url.split("//")[0]);
  }

  public String getFileName(String fileName) {
    if (StringUtils.isBlank(fileName)) {
      fileName = "";
    }
    return UUID.randomUUID().toString().replace(JOINER, "").toLowerCase() + JOINER + fileName;
  }

  @Override
  public String upload(@NonNull String fileName, InputStream inputStream)
      throws StorageProviderException {
    return null;
  }

  @Override
  public String download(String path) throws StorageProviderException {
    return null;
  }
}
