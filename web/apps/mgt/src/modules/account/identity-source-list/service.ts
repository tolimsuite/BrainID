import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  IdentitySourceCreateParam,
  IdentitySourceCreateResult,
  IdentitySourceListResult
} from '@brainid/api-client';

export interface IdentitySourceListQuery {
  current?: number;
  pageSize?: number;
  name?: string;
}

export async function getIdentityProviderList(
  query: IdentitySourceListQuery = {}
): Promise<{ list: IdentitySourceListResult[]; total: number }> {
  const { data } = await apiClient.identitySourceManagement.mgtIdentitySourceGetIdentitySourceList({
    current: query.current,
    pageSize: query.pageSize,
    name: query.name
  });
  return {
    list: data.success && data.result ? (data.result.list ?? []) : [],
    total: data.result?.pagination?.total ?? 0
  };
}

export async function createIdentitySource(
  params: IdentitySourceCreateParam
): Promise<{ success?: boolean; result?: IdentitySourceCreateResult }> {
  const { data } = await apiClient.identitySourceManagement.mgtIdentitySourceCreateIdentitySource({
    identitySourceCreateParam: params
  });
  return data;
}

export async function enableIdentitySource(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.identitySourceManagement.mgtIdentitySourceEnableIdentitySource({
    id
  });
  return data;
}

export async function disableIdentitySource(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.identitySourceManagement.mgtIdentitySourceDisableIdentitySource({
    id
  });
  return data;
}

export async function deleteIdentitySource(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.identitySourceManagement.mgtIdentitySourceDeleteIdentitySource({
    id
  });
  return data;
}
