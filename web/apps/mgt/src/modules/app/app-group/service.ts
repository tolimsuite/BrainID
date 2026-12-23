import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  AppGroupCreateParam,
  AppGroupGetResult,
  AppGroupUpdateParam
} from '@brainid/api-client';

export interface AppGroupListQuery {
  current?: number;
  pageSize?: number;
  name?: string;
}

export interface AppGroupListRow {
  id?: string;
  name?: string;
  code?: string;
  appCount?: number;
}

export async function getAppGroupList(
  query: AppGroupListQuery = {}
): Promise<{ list: AppGroupListRow[]; total: number }> {
  const { data } = await apiClient.appGroupManagement.mgtAppGroupGetAppGroupList({
    current: query.current,
    pageSize: query.pageSize,
    name: query.name
  });
  return {
    list: (data.success && data.result ? (data.result.list ?? []) : []) as AppGroupListRow[],
    total: data.result?.pagination?.total ?? 0
  };
}

export async function getAppGroup(id: string): Promise<AppGroupGetResult | undefined> {
  const { data } = await apiClient.appGroupManagement.mgtAppGroupGetAppGroup({ id });
  return data.success ? data.result : undefined;
}

export async function createAppGroup(
  params: AppGroupCreateParam
): Promise<{ success?: boolean; result?: unknown }> {
  const { data } = await apiClient.appGroupManagement.mgtAppGroupCreateAppGroup({
    appGroupCreateParam: params
  });
  return data;
}

export async function updateAppGroup(
  params: AppGroupUpdateParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appGroupManagement.mgtAppGroupUpdateAppGroup({
    appGroupUpdateParam: params
  });
  return data;
}

export async function removeAppGroup(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appGroupManagement.mgtAppGroupDeleteAppGroup({ id });
  return data;
}
