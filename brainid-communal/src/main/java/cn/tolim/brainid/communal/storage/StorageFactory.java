package cn.tolim.brainid.communal.storage;

import java.lang.reflect.Constructor;

public class StorageFactory {

  private StorageFactory() {}

  public static Storage getStorage(StorageConfig config) {
    try {
      Constructor<? extends Storage> constructor =
          config.getProvider().getStorage().getDeclaredConstructor(StorageConfig.class);
      return constructor.newInstance(config);
    } catch (Exception e) {
      throw new StorageProviderException(e.getMessage(), e);
    }
  }
}
