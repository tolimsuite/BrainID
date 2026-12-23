import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  ApiRestResultVoid,
  IdentitySourceConfigValidatorParam,
  IdentitySourceConfigGetResult,
  IdentitySourceConfigSaveParam,
  IdentitySourceCreateParam,
  IdentitySourceEventRecordListResult,
  IdentitySourceGetResult,
  IdentitySourceSyncHistoryListResult,
  IdentitySourceSyncRecordListResult
} from '@brainid/api-client';

export async function getIdentitySource(id: string): Promise<IdentitySourceGetResult | undefined> {
  const { data } = await apiClient.identitySourceManagement.mgtIdentitySourceGetIdentitySource({
    id
  });
  return data.success ? data.result : undefined;
}

export async function getIdentitySourceConfig(
  id: string
): Promise<IdentitySourceConfigGetResult | undefined> {
  const { data } =
    await apiClient.identitySourceManagement.mgtIdentitySourceGetIdentitySourceConfig({ id });
  return data.success ? data.result : undefined;
}

export async function updateIdentitySource(params: {
  id: string;
  name: string;
  remark?: string;
}): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.identitySourceManagement.mgtIdentitySourceUpdateIdentitySource({
    identitySourceUpdateParam: params
  });
  return data;
}

export async function saveIdentitySourceConfig(
  params: IdentitySourceConfigSaveParam
): Promise<ApiRestResultBoolean> {
  const { data } =
    await apiClient.identitySourceManagement.mgtIdentitySourceSaveIdentitySourceConfig({
      identitySourceConfigSaveParam: params
    });
  return data;
}

export async function identitySourceConfigValidator(params: {
  provider: 'dingtalk' | 'feishu';
  config: Record<string, string>;
}): Promise<ApiRestResultBoolean> {
  const { data } =
    await apiClient.identitySourceManagement.mgtIdentitySourceIdentitySourceConfigValidator({
      identitySourceConfigValidatorParam: {
        provider: params.provider as IdentitySourceConfigValidatorParam['provider'],
        config: params.config as unknown as IdentitySourceConfigValidatorParam['config']
      }
    });
  return data;
}

export async function executeIdentitySourceSync(id: string): Promise<ApiRestResultVoid> {
  const { data } =
    await apiClient.identitySourceSynchronization.mgtIdentitySourceSyncExecuteIdentitySourceSync({
      id
    });
  return data;
}

export interface SyncHistoryListQuery {
  identitySourceId: string;
  current?: number;
  pageSize?: number;
  objectType?: string;
  triggerType?: string;
  status?: string;
}

export async function getIdentitySourceSyncHistoryList(
  query: SyncHistoryListQuery
): Promise<{ list: IdentitySourceSyncHistoryListResult[]; total: number }> {
  const { data } =
    await apiClient.identitySourceSynchronization.mgtIdentitySourceSyncGetIdentitySourceSyncHistoryList(
      {
        identitySourceId: query.identitySourceId,
        current: query.current,
        pageSize: query.pageSize,
        objectType: query.objectType as never,
        triggerType: query.triggerType as never,
        status: query.status as never
      }
    );
  return {
    list: data.success && data.result ? (data.result.list ?? []) : [],
    total: data.result?.pagination?.total ?? 0
  };
}

export interface SyncRecordListQuery {
  syncHistoryId: string;
  objectType: string;
  current?: number;
  pageSize?: number;
  actionType?: string;
  status?: string;
}

export async function getIdentitySourceSyncRecordList(
  query: SyncRecordListQuery
): Promise<{ list: IdentitySourceSyncRecordListResult[]; total: number }> {
  const { data } =
    await apiClient.identitySourceSynchronization.mgtIdentitySourceSyncGetIdentitySourceSyncRecordList(
      {
        syncHistoryId: query.syncHistoryId,
        objectType: query.objectType as never,
        current: query.current,
        pageSize: query.pageSize,
        actionType: query.actionType as never,
        status: query.status as never
      }
    );
  return {
    list: data.success && data.result ? (data.result.list ?? []) : [],
    total: data.result?.pagination?.total ?? 0
  };
}

export interface EventRecordListQuery {
  identitySourceId: string;
  current?: number;
  pageSize?: number;
  actionType?: string;
  objectType?: string;
  status?: string;
}

export async function getIdentitySourceEventRecordList(
  query: EventRecordListQuery
): Promise<{ list: IdentitySourceEventRecordListResult[]; total: number }> {
  const { data } =
    await apiClient.identitySourceEvent.mgtIdentitySourceEventGetIdentitySourceSynchronizeRecordList(
      {
        identitySourceId: query.identitySourceId,
        current: query.current,
        pageSize: query.pageSize,
        actionType: query.actionType as never,
        objectType: query.objectType as never,
        status: query.status as never
      }
    );
  return {
    list: data.success && data.result ? (data.result.list ?? []) : [],
    total: data.result?.pagination?.total ?? 0
  };
}

export type { IdentitySourceCreateParam };
