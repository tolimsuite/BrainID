import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  IdentityProviderCreateParam,
  IdpUpdateParam,
  MgtIdentityProviderResult
} from '@brainid/api-client';

import type { ListIdentityProvider } from './data';

export interface IdpListQuery {
  category: string;
  current?: number;
  pageSize?: number;
  name?: string;
}

export async function getIdpList(
  query: IdpListQuery
): Promise<{ list: ListIdentityProvider[]; total: number }> {
  const { data } = await apiClient.identityProvider.mgtIdentityProviderGetIdentityProviderList({
    category: query.category,
    current: query.current,
    pageSize: query.pageSize,
    name: query.name
  });
  return {
    list: (data.success && data.result ? (data.result.list ?? []) : []) as ListIdentityProvider[],
    total: data.result?.pagination?.total ?? 0
  };
}

export async function getIdentityProvider(
  id: string
): Promise<{ success?: boolean; result?: MgtIdentityProviderResult }> {
  const { data } = await apiClient.identityProvider.mgtIdentityProviderGetIdentityProvider({ id });
  return data;
}

export async function createIdentityProvider(
  params: IdentityProviderCreateParam
): Promise<{ success?: boolean; result?: { id?: string; type?: string } }> {
  const { data } = await apiClient.identityProvider.mgtIdentityProviderCreateIdentityProvider({
    identityProviderCreateParam: params
  });
  return data;
}

export async function updateIdentityProvider(
  params: IdpUpdateParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.identityProvider.mgtIdentityProviderUpdateIdentityProvider({
    idpUpdateParam: params
  });
  return data;
}

export async function enableIdentityProvider(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.identityProvider.mgtIdentityProviderEnableIdentityProvider({
    id
  });
  return data;
}

export async function disableIdentityProvider(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.identityProvider.mgtIdentityProviderDisableIdentityProvider({
    id
  });
  return data;
}

export async function removeIdentityProvider(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.identityProvider.mgtIdentityProviderDeleteIdentityProvider({
    id
  });
  return data;
}
