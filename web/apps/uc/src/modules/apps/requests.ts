import { apiClient } from '@brainid/api-client';
import type { ApiRestResultBoolean, AppGroupListResult } from '@brainid/api-client';

import type { AppAccessRequestResult, AppLoginState, UcAppListItem } from './model';

export interface AppListQuery {
  name?: string;
  groupId?: string;
  loginState?: AppLoginState;
  current: number;
  pageSize: number;
}

export interface AppListPage {
  items: UcAppListItem[];
  current: number;
  total: number;
}

export interface AccessRequestApiResult {
  success?: boolean;
  message?: string;
  result?: AppAccessRequestResult;
}

export async function fetchAppList(query: AppListQuery): Promise<AppListPage> {
  const { data } = await apiClient.appManagement.ucAppGetAppList({
    name: query.name || undefined,
    groupId: query.groupId || undefined,
    loginState: query.loginState ?? 'all',
    current: query.current,
    pageSize: query.pageSize
  });
  if (!data.success) {
    throw new Error(data.message || 'app_list_request_failed');
  }
  const result = data.result;
  const items = (result?.list ?? []) as UcAppListItem[];
  return {
    items,
    total: result?.pagination?.total ?? items.length,
    current: result?.pagination?.current ?? query.current
  };
}

export async function fetchAppGroups(): Promise<AppGroupListResult[]> {
  const { data } = await apiClient.appManagement.ucAppGetAppGroupList({});
  return data.success ? (data.result ?? []) : [];
}

export async function createAccessRequest(
  appId: string,
  reason?: string
): Promise<AccessRequestApiResult> {
  const trimmedReason = reason?.trim();
  const { data } = await apiClient.appAccessRequest.ucAppAccessRequestCreateAppAccessRequest({
    appAccessRequestCreateParam: {
      appId,
      reason: trimmedReason ? trimmedReason : undefined
    }
  });
  return data;
}

export async function cancelAccessRequest(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appAccessRequest.ucAppAccessRequestCancelAppAccessRequest({
    id
  });
  return data;
}
