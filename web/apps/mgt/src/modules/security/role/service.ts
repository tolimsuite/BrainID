import { apiClient } from '@brainid/api-client';
import type {
  AdminPermissionGroupResult,
  AdminRoleCreateParam,
  AdminRoleResult,
  AdminRoleUpdateParam,
  ApiRestResultAdminRoleResult,
  ApiRestResultBoolean
} from '@brainid/api-client';

import type { RoleListQuery } from './data';

export async function getRoleList(
  query: RoleListQuery = {}
): Promise<{ list: AdminRoleResult[]; total: number }> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorGetRoleList({
    current: query.current,
    pageSize: query.pageSize,
    name: query.name
  });
  return data.success && data.result
    ? { list: data.result.list ?? [], total: data.result.pagination?.total ?? 0 }
    : { list: [], total: 0 };
}

export async function getRole(id: string): Promise<AdminRoleResult | undefined> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorGetRole({ id });
  return data.success ? data.result : undefined;
}

export async function createRole(
  param: AdminRoleCreateParam
): Promise<ApiRestResultAdminRoleResult> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorCreateRole({
    adminRoleCreateParam: param
  });
  return data;
}

export async function updateRole(
  id: string,
  param: AdminRoleUpdateParam
): Promise<ApiRestResultAdminRoleResult> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorUpdateRole({
    id,
    adminRoleUpdateParam: param
  });
  return data;
}

export async function deleteRole(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorDeleteRole({ id });
  return data;
}

export async function enableRole(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorEnableRole({ id });
  return data;
}

export async function disableRole(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorDisableRole({ id });
  return data;
}

export async function getPermissionList(): Promise<AdminPermissionGroupResult[]> {
  const { data } = await apiClient.systemAdministrator.mgtAdministratorGetPermissionList();
  return data.success ? (data.result ?? []) : [];
}
