package cn.tolim.brainid.communal.storage.impl;

import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.communal.storage.StorageProviderException;
import java.io.InputStream;
import org.jspecify.annotations.NonNull;

public class NoneStorage implements Storage {

  public NoneStorage() {}

  @Override
  public String upload(@NonNull String fileName, InputStream inputStream)
      throws StorageProviderException {
    throw new StorageProviderException("Storage provider is not configured");
  }

  @Override
  public String download(String path) throws StorageProviderException {
    throw new StorageProviderException("Storage provider is not configured");
  }
}
