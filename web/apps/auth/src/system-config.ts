import { apiClient } from '@brainid/api-client';
import { normalizeSystemBranding } from '@brainid/site-ui';
import type { SystemBranding } from '@brainid/site-ui';

export async function fetchSystemBranding(): Promise<SystemBranding> {
  try {
    const { data } = await apiClient.systemConfiguration.publicSystemGetSystemConfig();
    if (data.success && data.result) {
      return normalizeSystemBranding({
        name: data.result.name,
        iconUrl: data.result.iconUrl
      });
    }
  } catch {
    return normalizeSystemBranding();
  }
  return normalizeSystemBranding();
}
