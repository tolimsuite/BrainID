package cn.tolim.brainid.communal.storage.impl;

import cn.tolim.brainid.communal.storage.Storage;
import cn.tolim.brainid.communal.storage.StorageProviderException;
import cn.tolim.brainid.support.i18n.Messages;
import java.io.InputStream;
import org.jspecify.annotations.NonNull;

public class NoneStorage implements Storage {

  public NoneStorage() {}

  @Override
  public String upload(@NonNull String fileName, InputStream inputStream)
      throws StorageProviderException {
    throw new StorageProviderException(Messages.get("error.communal.storage.not_configured"));
  }

  @Override
  public String download(String path) throws StorageProviderException {
    throw new StorageProviderException(Messages.get("error.communal.storage.not_configured"));
  }
}
