import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  SystemConfigResult,
  SystemConfigSaveParam,
  SystemUiConfigResult,
  SystemUiConfigSaveParam
} from '@brainid/api-client';

export async function getSystemConfig(): Promise<SystemConfigResult | undefined> {
  const { data } = await apiClient.systemConfiguration.mgtSystemGetSystemConfig();
  return data.success ? data.result : undefined;
}

export async function saveSystemConfig(
  param: SystemConfigSaveParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemConfiguration.mgtSystemSaveSystemConfig({
    systemConfigSaveParam: param
  });
  return data;
}

export async function restoreSystemDefaults(): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemConfiguration.mgtSystemRestoreDefaults();
  return data;
}

export async function refreshSystemConfigCache(): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemConfiguration.mgtSystemRefreshCache();
  return data;
}

export async function getSystemUiConfig(): Promise<SystemUiConfigResult | undefined> {
  const { data } = await apiClient.systemConfiguration.mgtSystemGetUiConfig();
  return data.success ? data.result : undefined;
}

export async function saveSystemUiConfig(
  param: SystemUiConfigSaveParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemConfiguration.mgtSystemSaveUiConfig({
    systemUiConfigSaveParam: param
  });
  return data;
}

export async function restoreSystemUiDefaults(): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemConfiguration.mgtSystemRestoreUiConfig();
  return data;
}
