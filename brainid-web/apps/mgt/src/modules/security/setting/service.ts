import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  SecurityBasicSaveParam,
  SecurityDefensePolicyParam
} from '@brainid/api-client';

import type { BasicSettingConfig, SecurityDefensePolicyConfig } from './data';

export async function getBasicSettingConfig(): Promise<BasicSettingConfig | undefined> {
  const { data } = await apiClient.securityBasicSettings.mgtSecurityBasicGetBasicConfig();
  return data.success ? (data.result as BasicSettingConfig) : undefined;
}

export async function saveBasicSettingConfig(
  params: BasicSettingConfig
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.securityBasicSettings.mgtSecurityBasicSave({
    securityBasicSaveParam: params as SecurityBasicSaveParam
  });
  return data;
}

export async function getSecurityDefensePolicyConfig(): Promise<
  SecurityDefensePolicyConfig | undefined
> {
  const { data } =
    await apiClient.securityDefensePolicy.mgtSecurityDefensePolicyGetSecurityPolicyConfig();
  return data.success ? (data.result as SecurityDefensePolicyConfig) : undefined;
}

export async function saveSecurityDefensePolicyConfig(
  params: SecurityDefensePolicyConfig
): Promise<ApiRestResultBoolean> {
  const { data } =
    await apiClient.securityDefensePolicy.mgtSecurityDefensePolicySaveSecurityDefenseStrategyConfig(
      {
        securityDefensePolicyParam: params as SecurityDefensePolicyParam
      }
    );
  return data;
}
