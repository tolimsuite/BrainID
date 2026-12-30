import { apiClient } from '@brainid/api-client';
import type { ApiRestResultBoolean } from '@brainid/api-client';

import type { SessionList } from './data';

export interface SessionListQuery {
  current?: number;
  pageSize?: number;
  username?: string;
  userType?: string;
  userId?: string;
  appCode?: string;
  loginType?: string;
  deviceId?: string;
}

export interface RemoveSessionByDeviceParams {
  userId?: string;
  username?: string;
  deviceId: string;
}

export interface RemoveAllByUserParams {
  userId?: string;
  username?: string;
}

export async function getSessionList(
  query: SessionListQuery = {}
): Promise<{ list: SessionList[]; total: number }> {
  const { data } = await apiClient.sessionManagement.ucSessionManageList({
    username: query.username || undefined,
    userType: query.userType || undefined,
    userId: query.userId || undefined,
    appCode: query.appCode || undefined,
    loginType: query.loginType || undefined,
    deviceId: query.deviceId || undefined
  });
  const all = (data.success && Array.isArray(data.result) ? data.result : []) as SessionList[];
  const current = query.current ?? 1;
  const pageSize = query.pageSize ?? 10;
  const start = (current - 1) * pageSize;
  return { list: all.slice(start, start + pageSize), total: all.length };
}

export async function removeSessions(sessionIds: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.sessionManagement.ucSessionManageRemove({
    sessionIds
  });
  return data;
}

export async function removeByDevice(
  params: RemoveSessionByDeviceParams
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.sessionManagement.mgtSessionManageRemoveByDevice({
    userId: params.userId,
    username: params.username,
    deviceId: params.deviceId
  });
  return data;
}

export async function removeAllByUser(
  params: RemoveAllByUserParams
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.sessionManagement.mgtSessionManageRemoveAll(params);
  return data;
}
