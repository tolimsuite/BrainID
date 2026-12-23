import { apiClient } from '@brainid/api-client';
import type { Sort } from '@brainid/api-client';

import type { AuditList, AuditTypeGroup } from './data';

export interface AuditListQuery {
  userType: string;
  username?: string;
  eventType?: string[];
  eventStatus?: string;
  eventTime?: [string, string];
  current?: number;
  pageSize?: number;
  sorts?: Sort[];
}

export async function getAuditList(
  query: AuditListQuery
): Promise<{ list: AuditList[]; total: number }> {
  const { data } = await apiClient.systemAudit.auditAuditGetAuditList({
    userType: query.userType,
    username: query.username,
    eventType: query.eventType as never,
    eventStatus: query.eventStatus as never,
    startEventTime: query.eventTime?.[0],
    endEventTime: query.eventTime?.[1],
    current: query.current,
    pageSize: query.pageSize,
    sorts: query.sorts
  });
  return {
    list: (data.success && data.result ? (data.result.list ?? []) : []) as AuditList[],
    total: data.result?.pagination?.total ?? 0
  };
}

export async function getAuditTypes(userType: string): Promise<AuditTypeGroup[]> {
  const { data } = await apiClient.systemAudit.auditAuditGetAuditDict({ userType });
  return data.success && Array.isArray(data.result) ? (data.result as AuditTypeGroup[]) : [];
}
