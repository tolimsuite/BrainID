import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  AppAccessPolicyCreateParam,
  AppAccessPolicyResult,
  AppAccountListResult,
  AppAccountRequest,
  AppCertListResult,
  MgtAppGroupListResult,
  AppSaveConfigParam,
  AppUpdateParam
} from '@brainid/api-client';

import type { PositionOption } from '@brainid/site-ui';

import type { GetApp } from './data';

export async function getApp(id: string): Promise<GetApp | undefined> {
  const { data } = await apiClient.appManagement.mgtAppGetApp({ id });
  return data.success ? (data.result as GetApp) : undefined;
}

export async function updateApp(params: AppUpdateParam): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appManagement.mgtAppUpdateApp({ appUpdateParam: params });
  return data;
}

export async function getAppConfig(appId: string): Promise<Record<string, unknown> | undefined> {
  const { data } = await apiClient.appManagement.mgtAppGetAppConfig({ appId });
  return data.success ? (data.result as unknown as Record<string, unknown>) : undefined;
}

export async function saveAppConfig(params: AppSaveConfigParam): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appManagement.mgtAppSaveAppConfig({
    appSaveConfigParam: params
  });
  return data;
}

export async function getCertList(
  appId: string,
  usingType?: string
): Promise<AppCertListResult[]> {
  const { data } = await apiClient.appCertificate.mgtAppCertGetAppCertListResult({
    appId,
    usingType: usingType as never
  });
  return data.success && Array.isArray(data.result) ? data.result : [];
}

export interface AppAccountQuery {
  appId: string;
  current?: number;
  pageSize?: number;
  username?: string;
  account?: string;
}

export async function getAppAccountList(
  query: AppAccountQuery
): Promise<{ list: AppAccountListResult[]; total: number }> {
  const { data } = await apiClient.appAccount.mgtAppAccountGetAppAccountList({
    appId: query.appId,
    current: query.current,
    pageSize: query.pageSize,
    username: query.username,
    account: query.account
  });
  return {
    list: data.success && data.result ? (data.result.list ?? []) : [],
    total: data.result?.pagination?.total ?? 0
  };
}

export async function createAccount(params: AppAccountRequest): Promise<ApiRestResultBoolean> {


  const { data } = await apiClient.appAccount.ucAppAccountCreateAppAccount({
    appAccountRequest: params as never
  });
  return data;
}

export async function removeAccount(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appAccount.ucAppAccountDeleteAppAccount({ id });
  return data;
}

export async function updateAppAccountActivateDefault(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appAccount.ucAppAccountUpdateAppAccountSetDefault({ id });
  return data;
}

export async function updateAppAccountDeactivateDefault(
  id: string
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appAccount.ucAppAccountUpdateAppAccountUnsetDefault({ id });
  return data;
}

export interface AppAccessPolicyQuery {
  appId: string;
  current?: number;
  pageSize?: number;
  subjectName?: string;
  subjectType?: 'ROLE' | 'USER' | 'ORGANIZATION' | 'USER_GROUP' | 'POSITION' | 'CLIENT';
}

export async function getAppAccessPolicyList(
  query: AppAccessPolicyQuery
): Promise<{ list: AppAccessPolicyResult[]; total: number }> {
  const { data } = await apiClient.appAccessPolicy.mgtAppAccessPolicyGetAppAccessPolicyList({
    appId: query.appId,
    current: query.current,
    pageSize: query.pageSize,
    subjectName: query.subjectName,
    subjectType: query.subjectType
  });
  return {
    list: data.success && data.result ? (data.result.list ?? []) : [],
    total: data.result?.pagination?.total ?? 0
  };
}

export async function createAppAccessPolicy(
  params: AppAccessPolicyCreateParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appAccessPolicy.mgtAppAccessPolicyCreateAppAccessPolicy({
    appAccessPolicyCreateParam: params
  });
  return data;
}

export async function enableAppAccessPolicy(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appAccessPolicy.mgtAppAccessPolicyEnableAppAccessPolicy({ id });
  return data;
}

export async function disableAppAccessPolicy(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appAccessPolicy.mgtAppAccessPolicyDisableAppAccessPolicy({ id });
  return data;
}

export async function removeAppAccessPolicy(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appAccessPolicy.mgtAppAccessPolicyDeleteAppAccessPolicy({ id });
  return data;
}

export interface AppGroupOption {
  label: string;
  value: string;
}

export async function getAllAppGroupList(): Promise<AppGroupOption[]> {
  const { data } = await apiClient.appGroupManagement.mgtAppGroupGetAppGroupList({
    current: 1,
    pageSize: 200
  });
  const list: MgtAppGroupListResult[] =
    data.success && data.result ? (data.result.list ?? []) : [];
  return list
    .filter((item) => item.id)
    .map((item) => ({ label: item.name ?? '', value: item.id as string }));
}

export interface SelectUser {
  id: string;
  username: string;
  fullName: string;
  avatar?: string;
}

export async function searchUsers(keyword?: string): Promise<SelectUser[]> {
  const { data } = await apiClient.userManagement.mgtUserGetUserList({
    current: 1,
    pageSize: 20,
    username: keyword
  } as never);
  const list = data.success && data.result ? (data.result.list ?? []) : [];
  return list.map((item) => ({
    id: item.id ?? '',
    username: item.username ?? '',
    fullName: item.fullName ?? '',
    avatar: item.avatar
  }));
}

export async function fetchUsersByIds(ids: string[]): Promise<SelectUser[]> {
  const users = await Promise.all(
    ids.map(async (id) => {
      const { data } = await apiClient.userManagement.mgtUserGetUser({ id });
      if (!data.success || !data.result) {
        return null;
      }
      const user: SelectUser = {
        id: data.result.id ?? id,
        username: data.result.username ?? '',
        fullName: data.result.fullName ?? '',
        avatar: data.result.avatar
      };
      return user;
    })
  );
  return users.filter((user) => user !== null) as SelectUser[];
}

export interface SelectUserGroup {
  id: string;
  name: string;
}

export async function fetchUserGroups(page: {
  current?: number;
  pageSize?: number;
  name?: string;
}): Promise<{ data: SelectUserGroup[]; total?: number }> {
  const { data } = await apiClient.userGroup.mgtUserGroupGetUserGroupList({
    current: page.current,
    pageSize: page.pageSize,
    name: page.name
  });
  const list = data.success && data.result ? (data.result.list ?? []) : [];
  return {
    data: list
      .filter((item) => item.id)
      .map((item) => ({ id: item.id as string, name: item.name ?? '' })),
    total: data.result?.pagination?.total ?? 0
  };
}

export async function fetchPositions(): Promise<PositionOption[]> {
  const positions: PositionOption[] = [];
  const pageSize = 200;
  let current = 1;
  for (;;) {
    const { data } = await apiClient.position.mgtPositionGetPositionList({
      current,
      pageSize
    });
    if (!data.success || !data.result) {
      return positions;
    }
    const list = data.result.list ?? [];
    for (const position of list) {
      if (position.id) {
        positions.push({
          id: position.id,
          name: position.name ?? position.code ?? position.id,
          code: position.code
        });
      }
    }
    const total = data.result.pagination?.total;
    if (list.length < pageSize || (total !== undefined && positions.length >= total)) {
      break;
    }
    current += 1;
  }
  return positions;
}
