import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  StorageConfigSaveParam,
  StorageProviderConfigResult
} from '@brainid/api-client';

export async function getStorageConfig(): Promise<StorageProviderConfigResult | undefined> {
  const { data } = await apiClient.storageConfiguration.mgtStorageGetStorageConfig();
  return data.success ? data.result : undefined;
}

export async function saveStorageConfig(
  params: StorageConfigSaveParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.storageConfiguration.mgtStorageSaveStorageConfig({
    storageConfigSaveParam: params
  });
  return data;
}

export async function disableStorage(): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.storageConfiguration.mgtStorageDisableStorage();
  return data;
}
