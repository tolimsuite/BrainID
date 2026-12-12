import { apiClient } from '@brainid/api-client';
import type {
  AdministratorCreateParam,
  AdministratorListResult,
  AdministratorResult,
  AdministratorUpdateParam,
  ApiRestResultBoolean,
  MgtAdministratorAdministratorParamCheckTypeEnum
} from '@brainid/api-client';

import type { ParamCheckType } from '@/constant';

import type { AdministratorListQuery } from './data';

function encodePassword(value: string): string {
  const bytes = new TextEncoder().encode(value);
  let binary = '';
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

export async function getAdministratorList(
  query: AdministratorListQuery
): Promise<{ list: AdministratorListResult[]; total: number }> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorGetAdministratorList({
    current: query.current,
    pageSize: query.pageSize,
    username: query.username,
    phone: query.phone,
    email: query.email
  });
  return data.success && data.result
    ? { list: data.result.list ?? [], total: data.result.pagination?.total ?? 0 }
    : { list: [], total: 0 };
}

export interface CandidateUserOption {
  label: string;
  value: string;
}

export async function searchCandidateUsers(keyword?: string): Promise<CandidateUserOption[]> {
  const { data } = await apiClient.userManagement.mgtUserGetUserList({
    current: 1,
    pageSize: 20,
    username: keyword
  });
  const list = data.success && data.result?.list ? data.result.list : [];
  return list
    .map((user) => ({
      value: user.id ?? '',
      label:
        user.fullName && user.username
          ? `${user.username} (${user.fullName})`
          : (user.username ?? '')
    }))
    .filter((option) => option.value !== '');
}

export async function createAdministrator(
  params: AdministratorCreateParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorCreateAdministrator({
    administratorCreateParam: params
  });
  return data;
}

export async function updateAdministrator(
  params: AdministratorUpdateParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorUpdateAdministrator({
    administratorUpdateParam: params
  });
  return data;
}

export async function deleteAdministrator(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorDeleteAdministrator({ id });
  return data;
}

export async function getAdministrator(id: string): Promise<AdministratorResult | undefined> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorGetAdministrator({ id });
  return data.success ? data.result : undefined;
}

export async function enableAdministrator(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorEnableAdministrator({ id });
  return data;
}

export async function disableAdministrator(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorDisableAdministrator({ id });
  return data;
}

export async function resetAdministratorPassword(
  id: string,
  password: string
): Promise<ApiRestResultBoolean> {
  const { data } =
    await apiClient.systemAdministrator.mgtAdministratorResetAdministratorPassword({
      id,
      password: encodePassword(password)
    });
  return data;
}

export async function administratorParamCheck(
  type: ParamCheckType,
  value: string,
  id?: string
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorAdministratorParamCheck({
    type: type as MgtAdministratorAdministratorParamCheckTypeEnum,
    value,
    id: id ?? ''
  });
  return data;
}
