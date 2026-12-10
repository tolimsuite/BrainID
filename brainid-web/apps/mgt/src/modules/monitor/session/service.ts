import { apiClient } from '@brainid/api-client';
import type { ApiRestResultBoolean } from '@brainid/api-client';

import type { SessionList } from './data';

export interface SessionListQuery {
  current?: number;
  pageSize?: number;
  username?: string;
  userType?: string;
}

export async function getSessionList(
  query: SessionListQuery = {}
): Promise<{ list: SessionList[]; total: number }> {
  const { data } = await apiClient.sessionManagement.portalSessionManageList({
    params: {
      username: query.username || undefined,
      userType: query.userType || undefined
    }
  });
  const all = (data.success && Array.isArray(data.result) ? data.result : []) as SessionList[];
  const current = query.current ?? 1;
  const pageSize = query.pageSize ?? 10;
  const start = (current - 1) * pageSize;
  return { list: all.slice(start, start + pageSize), total: all.length };
}

export async function removeSessions(sessionIds: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.sessionManagement.portalSessionManageRemove({
    params: { sessionIds }
  });
  return data;
}
