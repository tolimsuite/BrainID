import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  ApiRestResultString,
  AuthenticationPolicyResult,
  AuthenticationPolicySaveParam,
  BatchUserResult,
  OrganizationChildResult,
  OrganizationRootResult,
  RegionOptionResult
} from '@brainid/api-client';
import type { OrgTreeNode, PositionOption, UserData, UserGroup, UserGroupPage } from '@brainid/site-ui';
import { searchUsers } from '@/utils/user-search';

export interface PolicyListQuery {
  current?: number;
  pageSize?: number;
  name?: string;
  enabled?: boolean;
}

export async function getPolicyList(
  query: PolicyListQuery
): Promise<{ list: AuthenticationPolicyResult[]; total: number }> {
  const { data } = await apiClient.authenticationPolicy.mgtAuthenticationPolicyGetPolicyList({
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

export async function getPolicy(id: string): Promise<AuthenticationPolicyResult | undefined> {
  const { data } = await apiClient.authenticationPolicy.mgtAuthenticationPolicyGetPolicy({ id });
  return data.success ? data.result : undefined;
}

export async function createPolicy(
  param: AuthenticationPolicySaveParam
): Promise<ApiRestResultString> {
  const { data } = await apiClient.authenticationPolicy.mgtAuthenticationPolicyCreatePolicy({
    authenticationPolicySaveParam: param
  });
  return data;
}

export async function updatePolicy(
  id: string,
  param: AuthenticationPolicySaveParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.authenticationPolicy.mgtAuthenticationPolicyUpdatePolicy({
    id,
    authenticationPolicySaveParam: param
  });
  return data;
}

export async function deletePolicy(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.authenticationPolicy.mgtAuthenticationPolicyDeletePolicy({ id });
  return data;
}

export async function enablePolicy(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.authenticationPolicy.mgtAuthenticationPolicyEnablePolicy({ id });
  return data;
}

export async function disablePolicy(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.authenticationPolicy.mgtAuthenticationPolicyDisablePolicy({ id });
  return data;
}

export async function getRegionOptions(): Promise<RegionOptionResult[]> {
  const { data } = await apiClient.authenticationPolicy.mgtAuthenticationPolicyGetRegions();
  return data.success ? (data.result ?? []) : [];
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
