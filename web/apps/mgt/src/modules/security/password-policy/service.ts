import { apiClient } from '@brainid/api-client';
import type { ApiRestResultBoolean, PasswordPolicySaveParam } from '@brainid/api-client';

import type { PasswordPolicyConfig, WeakPasswordLib } from './data';

export async function getPasswordPolicyConfig(): Promise<PasswordPolicyConfig | undefined> {
  const { data } = await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicyConfig();
  return data.success ? (data.result as PasswordPolicyConfig) : undefined;
}

export async function savePasswordPolicyConfig(
  params: PasswordPolicyConfig
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicySave({
    passwordPolicySaveParam: params as PasswordPolicySaveParam
  });
  return data;
}

export async function getWeakPasswordLib(): Promise<WeakPasswordLib[]> {
  const { data } =
    await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicyGetWeakPasswordLibList();
  return data.success && Array.isArray(data.result)
    ? data.result.map((item) => ({ value: item.value ?? '' }))
    : [];
}
