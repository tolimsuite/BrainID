import { apiClient } from '@brainid/api-client';
import type {
  AdminRoleResult,
  AdministratorCreateParam,
  AdministratorListResult,
  AdministratorResult,
  AdministratorUpdateParam,
  ApiRestResultBoolean,
  MgtAdministratorAdministratorParamCheckTypeEnum
} from '@brainid/api-client';

import type { ParamCheckType } from '@/constant';
import { searchUsers } from '@/utils/user-search';

import type { AdministratorListQuery } from './data';

export async function getAdministratorList(
  query: AdministratorListQuery
): Promise<{ list: AdministratorListResult[]; total: number }> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorGetAdministratorList({
    current: query.current,
    pageSize: query.pageSize,
    username: query.username,
    fullName: query.fullName,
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
  const list = await searchUsers({ keyword });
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
      administratorResetPasswordParam: { id, password }
    });
  return data;
}

export async function getRoleList(query: { current?: number; pageSize?: number; name?: string } = {}): Promise<{ list: AdminRoleResult[]; total: number }> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorGetRoleList({
    current: query.current,
    pageSize: query.pageSize,
    name: query.name
  });
  return data.success && data.result
    ? { list: data.result.list ?? [], total: data.result.pagination?.total ?? 0 }
    : { list: [], total: 0 };
}

export async function getAllRoles(): Promise<AdminRoleResult[]> {
  const roles: AdminRoleResult[] = [];
  let current = 1;
  for (;;) {
    const { list, total } = await getRoleList({ current, pageSize: 200 });
    roles.push(...list);
    if (list.length === 0 || roles.length >= total) {
      return roles;
    }
    current += 1;
  }
}

export async function assignRoles(
  userId: string,
  roleIds: string[]
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorAssignRoles({
    administratorAssignRolesParam: { userId, roleIds }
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
