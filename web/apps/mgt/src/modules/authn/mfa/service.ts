import { apiClient } from '@brainid/api-client';
import type { ApiRestResultBoolean, MfaConfigurationResult } from '@brainid/api-client';

import type { MfaMethod } from './data';

export async function getMfaConfiguration(): Promise<MfaConfigurationResult | undefined> {
  const { data } = await apiClient.mFAConfiguration.mgtMfaConfigurationGetMfaConfiguration();
  return data.success ? data.result : undefined;
}

export async function saveMfaConfiguration(
  enabledMethods: MfaMethod[]
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.mFAConfiguration.mgtMfaConfigurationSaveMfaConfiguration({
    mfaConfigurationSaveParam: { enabledMethods }
  });
  return data;
}
