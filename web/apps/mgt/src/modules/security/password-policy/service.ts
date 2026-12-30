import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  ApiRestResultString,
  BatchUserResult,
  OrganizationChildResult,
  OrganizationRootResult,
  PasswordPolicyResult,
  PasswordPolicySaveParam,
  PasswordPolicyUpsertParam
} from '@brainid/api-client';
import type { OrgTreeNode, PositionOption, UserData, UserGroup, UserGroupPage } from '@brainid/site-ui';
import { searchUsers } from '@/utils/user-search';

import type { PasswordPolicyConfig, WeakPasswordLib } from './data';

export async function getPasswordPolicyConfig(): Promise<PasswordPolicyConfig | undefined> {
  const { data } = await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicyConfig();
  return data.success ? (data.result as PasswordPolicyConfig) : undefined;
}

export async function savePasswordPolicyConfig(
  params: PasswordPolicyConfig
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicySave({
    passwordPolicySaveParam: params as PasswordPolicySaveParam
  });
  return data;
}

export async function getWeakPasswordLib(): Promise<WeakPasswordLib[]> {
  const { data } =
    await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicyGetWeakPasswordLibList();
  return data.success && Array.isArray(data.result)
    ? data.result.map((item) => ({ value: item.value ?? '' }))
    : [];
}

export interface PasswordPolicyListQuery {
  current?: number;
  pageSize?: number;
  name?: string;
  enabled?: boolean;
}

export async function getPasswordPolicyList(
  query: PasswordPolicyListQuery = {}
): Promise<{ list: PasswordPolicyResult[]; total: number }> {
  const { data } =
    await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicyListPasswordPolicies({
      current: query.current,
      pageSize: query.pageSize,
      name: query.name,
      enabled: query.enabled
    });
  return {
    list: data.success && data.result ? (data.result.list ?? []) : [],
    total: data.result?.pagination?.total ?? 0
  };
}

export async function getPasswordPolicy(
  id: string
): Promise<PasswordPolicyResult | undefined> {
  const { data } =
    await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicyGetPasswordPolicy({ id });
  return data.success ? data.result : undefined;
}

export async function getAllPasswordPolicyIds(): Promise<string[]> {
  const ids: string[] = [];
  let current = 1;
  for (;;) {
    const { list, total } = await getPasswordPolicyList({ current, pageSize: 200 });
    ids.push(
      ...list
        .map((item) => item.id)
        .filter((value): value is string => Boolean(value))
    );
    if (list.length === 0 || ids.length >= total) {
      return ids;
    }
    current += 1;
  }
}

export async function createPasswordPolicy(
  param: PasswordPolicyUpsertParam
): Promise<ApiRestResultString> {
  const { data } =
    await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicyCreatePasswordPolicy({
      passwordPolicyUpsertParam: param
    });
  return data;
}

export async function updatePasswordPolicy(
  id: string,
  param: PasswordPolicyUpsertParam
): Promise<ApiRestResultBoolean> {
  const { data } =
    await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicyUpdatePasswordPolicy({
      id,
      passwordPolicyUpsertParam: param
    });
  return data;
}

export async function deletePasswordPolicy(id: string): Promise<ApiRestResultBoolean> {
  const { data } =
    await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicyDeletePasswordPolicy({ id });
  return data;
}

export async function enablePasswordPolicy(id: string): Promise<ApiRestResultBoolean> {
  const { data } =
    await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicyEnablePasswordPolicy({
      id
    });
  return data;
}

export async function disablePasswordPolicy(id: string): Promise<ApiRestResultBoolean> {
  const { data } =
    await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicyDisablePasswordPolicy({
      id
    });
  return data;
}

export async function sortPasswordPolicies(ids: string[]): Promise<ApiRestResultBoolean> {
  const { data } =
    await apiClient.passwordPolicyConfiguration.mgtSecurityPasswordPolicySortPasswordPolicies({
      passwordPolicySortParam: { ids }
    });
  return data;
}

function toUserData(user: {
  id?: string;
  username?: string;
  fullName?: string;
  avatar?: string;
  orgDisplayPath?: string;
}): UserData {
  return {
    id: user.id ?? '',
    username: user.username ?? '',
    fullName: user.fullName ?? user.username ?? '',
    avatar: user.avatar,
    orgDisplayPath: user.orgDisplayPath
  };
}

export async function searchPolicyUsers(keyword?: string): Promise<UserData[]> {
  const users = await searchUsers({ keyword, includeAdministrator: true });
  return users.map(toUserData);
}

export async function fetchPolicyUsersByIds(ids: string[]): Promise<UserData[]> {
  if (ids.length === 0) {
    return [];
  }
  const { data } = await apiClient.userManagement.mgtUserBatchGetUser({ ids });
  return (data.success ? (data.result ?? []) : []).map((user: BatchUserResult) =>
    toUserData(user)
  );
}

export async function fetchPolicyUserGroups(page: {
  current: number;
  pageSize: number;
}): Promise<UserGroupPage> {
  const { data } = await apiClient.userGroup.mgtUserGroupGetUserGroupList({
    current: page.current,
    pageSize: page.pageSize
  });
  const list: UserGroup[] = (data.success ? (data.result?.list ?? []) : []).map((group) => ({
    id: group.id ?? '',
    name: group.name
  }));
  return { data: list, total: data.result?.pagination?.total ?? 0 };
}

export async function fetchPolicyPositions(): Promise<PositionOption[]> {
  const options: PositionOption[] = [];
  const pageSize = 200;
  let current = 1;
  for (;;) {
    const { data } = await apiClient.position.mgtPositionGetPositionList({
      current,
      pageSize
    });
    if (!data.success || !data.result) {
      return options;
    }
    const list = data.result.list ?? [];
    for (const position of list) {
      if (position.id) {
        options.push({
          id: position.id,
          name: position.name ?? position.code ?? position.id,
          code: position.code
        });
      }
    }
    const total = data.result.pagination?.total;
    if (list.length < pageSize || (total !== undefined && options.length >= total)) {
      break;
    }
    current += 1;
  }
  return options;
}

function toOrgTreeNode(
  organization: OrganizationChildResult | OrganizationRootResult
): OrgTreeNode {
  return {
    id: organization.id ?? '',
    name: organization.name ?? '',
    isLeaf: organization.isLeaf
  };
}

export async function fetchPolicyOrgRoot(): Promise<OrgTreeNode | undefined> {
  const { data } = await apiClient.organization.mgtOrganizationGetRootOrganization();
  return data.success && data.result ? toOrgTreeNode(data.result) : undefined;
}

export async function fetchPolicyOrgChildren(id: string): Promise<OrgTreeNode[]> {
  const { data } = await apiClient.organization.mgtOrganizationGetChildOrganization({
    parentId: id
  });
  return data.success ? (data.result ?? []).map(toOrgTreeNode) : [];
}
