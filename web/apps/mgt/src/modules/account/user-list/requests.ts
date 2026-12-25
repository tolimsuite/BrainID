import { apiClient } from '@brainid/api-client';
import type {
  ApiRestResultBoolean,
  ApiRestResultUserGroupRefreshResult,
  ApiRestResultUserGroupRulePreviewResult,
  OrganizationChildResult,
  PageUserGroupRuleHistoryResult,
  PageUserGroupListResult,
  PageUserGroupMemberListResult,
  UserGroupCreateParam,
  UserGroupExceptionType,
  UserGroupResult,
  UserGroupUpdateParam,
  OrganizationCreateParam,
  OrganizationResult,
  OrganizationRootResult,
  OrganizationUpdateParam,
  PageUserListResult,
  SearchOrganizationTreeResult,
  UserCreateParam,
  UserResult,
  UserUpdateParam
} from '@brainid/api-client';
import { randomPassword } from '@brainid/site-utils';
import type { Sort } from '@brainid/api-client';
import { searchUsers } from '@/utils/user-search';
import type { RuleGroup } from '../user-group-rule';

export type ParamCheckType = 'EMAIL' | 'PHONE' | 'NAME' | 'CODE' | 'USERNAME';

export interface UserListQuery {
  current?: number;
  pageSize?: number;
  username?: string;
  fullName?: string;
  email?: string;
  phone?: string;
  status?: string;
  dataOrigin?: string;
  organizationId?: string;
  inclSubOrganization?: boolean;
  keyword?: string;
  includeAdministrator?: boolean;
}

export interface PasswordResetConfig {
  enableNotice?: boolean;
  noticeChannels?: ('mail' | 'sms')[];
}

export interface ResetPasswordPayload {
  id: string;
  password: string;
  passwordResetConfig?: PasswordResetConfig;
}

function encodePassword(value: string): string {
  const bytes = new TextEncoder().encode(value);
  let binary = '';
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

export async function getRootOrganization(): Promise<OrganizationRootResult | undefined> {
  const { data } = await apiClient.organization.mgtOrganizationGetRootOrganization();
  return data.success ? data.result : undefined;
}

export async function getChildOrganization(
  parentId: string
): Promise<OrganizationChildResult[]> {
  const { data } = await apiClient.organization.mgtOrganizationGetChildOrganization({ parentId });
  return data.success ? (data.result ?? []) : [];
}

export async function getSearchOrganizationTree(
  keyWord: string
): Promise<SearchOrganizationTreeResult[]> {
  const { data } = await apiClient.organization.mgtOrganizationFilterOrganizationTree({ keyWord });
  return data.success ? (data.result ?? []) : [];
}

export async function getOrganization(id: string): Promise<OrganizationResult | undefined> {
  const { data } = await apiClient.organization.mgtOrganizationGetOrganization({ id });
  return data.success ? data.result : undefined;
}

export async function createOrganization(
  params: OrganizationCreateParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.organization.mgtOrganizationCreateOrganization({
    organizationCreateParam: params
  });
  return data;
}

export async function updateOrganization(
  params: OrganizationUpdateParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.organization.mgtOrganizationUpdateOrganization({
    organizationUpdateParam: params
  });
  return data;
}

export async function removeOrganization(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.organization.mgtOrganizationDeleteOrganization({ id });
  return data;
}

export async function moveOrganization(
  id: string,
  parentId: string
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.organization.mgtOrganizationMoveOrganization({ id, parentId });
  return data;
}

export async function getUserList(query: UserListQuery): Promise<PageUserListResult> {
  type ListRequest = NonNullable<Parameters<typeof apiClient.userManagement.mgtUserGetUserList>[0]>;
  const { data } = await apiClient.userManagement.mgtUserGetUserList({
    current: query.current,
    pageSize: query.pageSize,
    username: query.username,
    fullName: query.fullName,
    email: query.email,
    phone: query.phone,
    organizationId: query.organizationId,
    inclSubOrganization: query.inclSubOrganization,
    status: query.status,
    dataOrigin: query.dataOrigin,
    keyword: query.keyword,
    includeAdministrator: query.includeAdministrator
  } as ListRequest);
  return data.success && data.result ? data.result : { list: [] };
}

export async function getUser(id: string): Promise<UserResult | undefined> {
  const { data } = await apiClient.userManagement.mgtUserGetUser({ id });
  return data.success ? data.result : undefined;
}

export async function createUser(params: UserCreateParam): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userManagement.mgtUserCreateUser({ userCreateParam: params });
  return data;
}

export async function updateUser(params: UserUpdateParam): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userManagement.mgtUserUpdateUser({ userUpdateParam: params });
  return data;
}

export async function mergeUser(
  sourceUserId: string,
  targetUserId: string
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userManagement.mgtUserMergeUser({
    userMergeParam: { sourceUserId, targetUserId }
  });
  return data;
}

export interface MergeTargetOption {
  label: string;
  value: string;
}

export async function searchMergeTargets(
  keyword: string | undefined,
  excludeId: string
): Promise<MergeTargetOption[]> {
  const users = await searchUsers({ keyword, includeAdministrator: true });
  return users
    .filter((user) => user.id && user.id !== excludeId)
    .map((user) => ({
      value: user.id ?? '',
      label:
        user.fullName && user.username
          ? `${user.username} (${user.fullName})`
          : (user.username ?? '')
    }));
}

export async function removeUser(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userManagement.mgtUserDeleteUser({ id });
  return data;
}

export async function removeBatchUser(ids: string[]): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userManagement.mgtUserBatchDeleteUser({ ids });
  return data;
}

export async function userParamCheck(
  type: ParamCheckType,
  value: string,
  id?: string
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userManagement.mgtUserUserParamCheck({
    type,
    value,
    id: id ?? ''
  });
  return data;
}

export async function enableUser(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userManagement.mgtUserEnableUser({ id });
  return data;
}

export async function disableUser(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userManagement.mgtUserDisableUser({ id });
  return data;
}

export async function unlockUser(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userManagement.mgtUserUnlockUser({ id });
  return data;
}

export async function userResetPassword(
  params: ResetPasswordPayload
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userManagement.mgtUserResetUserPassword({
    resetPasswordParam: {
      id: params.id,
      password: encodePassword(params.password),
      passwordResetConfig: params.passwordResetConfig
    }
  });
  return data;
}

export async function passwordGenerate(): Promise<{ success: boolean; result: string }> {
  return { success: true, result: randomPassword(12) };
}

export async function getLoginAuditList(
  userId: string,
  current?: number,
  pageSize?: number,
  sorts?: Sort[]
): Promise<{ list?: import('@brainid/api-client').UserLoginAuditListResult[]; total?: number }> {
  const { data } = await apiClient.userManagement.mgtUserGetUserLoginAuditList({
    userId,
    current,
    pageSize,
    sorts
  });
  return data.success && data.result
    ? { list: data.result.list, total: data.result.pagination?.total ?? 0 }
    : { list: [] };
}

export async function getUserIdpBind(userId: string) {
  const { data } = await apiClient.userManagement.mgtUserGetUserIdpBindList({ userId });
  return data.success ? (data.result ?? []) : [];
}

export async function unbindIdp(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userManagement.mgtUserUnbindUserIdp({ id });
  return data;
}

export interface AppAccessPolicyQuery {
  current?: number;
  pageSize?: number;
  subjectId?: string;
  subjectType?: 'ROLE' | 'USER' | 'ORGANIZATION' | 'USER_GROUP' | 'CLIENT';
}

export async function getAppAccessPolicyList(query: AppAccessPolicyQuery) {
  const { data } = await apiClient.appAccessPolicy.mgtAppAccessPolicyGetAppAccessPolicyList({
    current: query.current,
    pageSize: query.pageSize,
    subjectId: query.subjectId,
    subjectType: query.subjectType
  });
  return data.success && data.result ? data.result : { list: [] };
}

export async function removeAppAccessPolicy(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.appAccessPolicy.mgtAppAccessPolicyDeleteAppAccessPolicy({ id });
  return data;
}

export interface UserGroupQuery {
  current?: number;
  pageSize?: number;
  name?: string;
  code?: string;
  groupType?: string;
}

export interface UserGroupMemberQuery {
  id: string;
  current?: number;
  pageSize?: number;
  fullName?: string;
}

export interface UserNotInGroupQuery {
  id: string;
  current?: number;
  pageSize?: number;
  keyword?: string;
}

export async function getUserGroupList(
  query: UserGroupQuery = {}
): Promise<PageUserGroupListResult> {
  const { data } = await apiClient.userGroup.mgtUserGroupGetUserGroupList({
    current: query.current,
    pageSize: query.pageSize,
    name: query.name,
    code: query.code,
    groupType: query.groupType
  });
  return data.success && data.result ? data.result : { list: [] };
}

export async function createUserGroup(
  params: UserGroupCreateParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userGroup.mgtUserGroupCreateUserGroup({
    userGroupCreateParam: params
  });
  return data;
}

export async function getUserGroup(id: string): Promise<UserGroupResult | undefined> {
  const { data } = await apiClient.userGroup.mgtUserGroupGetUserGroup({ id });
  return data.success ? data.result : undefined;
}

export async function updateUserGroup(
  params: UserGroupUpdateParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userGroup.mgtUserGroupUpdateUserGroup({
    userGroupUpdateParam: params
  });
  return data;
}

export async function removeUserGroup(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userGroup.mgtUserGroupDeleteUserGroup({ id });
  return data;
}

export async function updateUserGroupRule(
  id: string,
  filterRule: RuleGroup
): Promise<ApiRestResultUserGroupRefreshResult> {
  const { data } = await apiClient.userGroup.mgtUserGroupUpdateRule({
    userGroupRuleUpdateParam: {
      id,
      filterRule: filterRule as unknown as Record<string, unknown>
    }
  });
  return data;
}

export async function previewUserGroupRule(
  filterRule: RuleGroup
): Promise<ApiRestResultUserGroupRulePreviewResult> {
  const { data } = await apiClient.userGroup.mgtUserGroupPreviewRule({
    userGroupRulePreviewParam: {
      filterRule: filterRule as unknown as Record<string, unknown>
    }
  });
  return data;
}

export async function refreshUserGroup(
  id: string
): Promise<ApiRestResultUserGroupRefreshResult> {
  const { data } = await apiClient.userGroup.mgtUserGroupRefresh({ id });
  return data;
}

export async function enableUserGroup(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userGroup.mgtUserGroupEnable({ id });
  return data;
}

export async function disableUserGroup(id: string): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userGroup.mgtUserGroupDisable({ id });
  return data;
}

export interface UserGroupRuleHistoryQuery {
  current?: number;
  pageSize?: number;
}

export interface UserGroupExceptionQuery extends UserGroupRuleHistoryQuery {
  exceptionType: UserGroupExceptionType;
  fullName?: string;
}

export async function getUserGroupRuleHistory(
  id: string,
  query: UserGroupRuleHistoryQuery = {}
): Promise<PageUserGroupRuleHistoryResult> {
  const { data } = await apiClient.userGroup.mgtUserGroupGetRuleHistory({
    id,
    current: query.current,
    pageSize: query.pageSize
  });
  return data.success && data.result ? data.result : { list: [] };
}

export async function getUserGroupExceptionList(
  id: string,
  query: UserGroupExceptionQuery
): Promise<PageUserGroupMemberListResult> {
  const { data } = await apiClient.userGroup.mgtUserGroupGetExceptionList({
    id,
    exceptionType: query.exceptionType,
    current: query.current,
    pageSize: query.pageSize,
    fullName: query.fullName
  });
  return data.success && data.result ? data.result : { list: [] };
}

export async function addUserGroupExceptions(
  id: string,
  exceptionType: UserGroupExceptionType,
  userIds: string[]
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userGroup.mgtUserGroupAddException({
    id,
    userGroupExceptionAddParam: { exceptionType, userIds }
  });
  return data;
}

export async function removeUserGroupExceptions(
  id: string,
  exceptionType: UserGroupExceptionType,
  userIds: string[]
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userGroup.mgtUserGroupRemoveException({
    id,
    exceptionType,
    userIds
  });
  return data;
}

export async function getUserGroupMemberList(
  query: UserGroupMemberQuery
): Promise<PageUserGroupMemberListResult> {
  const { data } = await apiClient.userGroup.mgtUserGroupGetUserGroupMemberList({
    id: query.id,
    current: query.current,
    pageSize: query.pageSize,
    fullName: query.fullName
  });
  return data.success && data.result ? data.result : { list: [] };
}

export async function addMemberToUserGroup(
  id: string,
  userIds: string[]
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userGroup.mgtUserGroupAddMember({ id, userIds });
  return data;
}

export async function removeUserGroupMember(
  id: string,
  userIds: (string | number)[]
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.userGroup.mgtUserGroupRemoveMember({
    id,
    userIds: userIds.map(String)
  });
  return data;
}

export async function getUserListNotInGroup(
  query: UserNotInGroupQuery
): Promise<PageUserListResult> {
  const { data } = await apiClient.userManagement.mgtUserGetUserListNotInGroup({
    id: query.id,
    current: query.current,
    pageSize: query.pageSize,
    keyword: query.keyword
  });
  return data.success && data.result ? data.result : { list: [] };
}
