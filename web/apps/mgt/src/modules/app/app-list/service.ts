import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  UcAppGetAppListProtocolEnum
} from '@brainid/api-client';

import type { AppList } from './data';

export interface AppListQuery {
  current?: number;
  pageSize?: number;
  name?: string;
  protocol?: string;
}

export async function getAppList(
  query: AppListQuery = {}
): Promise<{ list: AppList[]; total: number }> {
  const { data } = await apiClient.appManagement.ucAppGetAppList({
    current: query.current,
    pageSize: query.pageSize,
    name: query.name,
    protocol: query.protocol
      ? (query.protocol.toUpperCase() as UcAppGetAppListProtocolEnum)
      : undefined
  });
  return {
    list: (data.result?.list ?? []) as AppList[],
    total: data.result?.pagination?.total ?? 0
  };
}

export async function enableApp(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appManagement.mgtAppEnableIdentitySource({ id });
  return data;
}

export async function disableApp(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appManagement.mgtAppDisableIdentitySource({ id });
  return data;
}

export async function removeApp(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appManagement.mgtAppDeleteApp({ id });
  return data;
}
