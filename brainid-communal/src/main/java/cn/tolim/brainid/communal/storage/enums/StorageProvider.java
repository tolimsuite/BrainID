package cn.tolim.brainid.communal.storage.enums;

import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.communal.storage.impl.*;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
import java.io.Serializable;

public enum StorageProvider implements Serializable {
  ALIYUN_OSS("aliyun_oss", AliYunOssStorage.class),

  TENCENT_COS("tencent_cos", TencentCosStorage.class),

  QINIU_KODO("qiniu_kodo", QiNiuKodoStorage.class),

  MINIO("minio", MinIoStorage.class),

  S3("s3", S3Storage.class);

  @JsonValue private final String code;

  private final Class<? extends Storage> storage;

  StorageProvider(String code, Class<? extends Storage> storage) {
    this.code = code;
    this.storage = storage;
  }

  public String getCode() {
    return code;
  }

  public String getDesc() {
    return Messages.get("display.storage_provider." + code);
  }

  public Class<? extends Storage> getStorage() {
    return storage;
  }

  @EnumConvert
  public static StorageProvider getType(String code) {
    StorageProvider[] values = values();
    for (StorageProvider status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    throw new NullPointerException(Messages.get("error.communal.enum.provider_not_found"));
  }

  @Override
  public String toString() {
    return this.code;
  }
}
