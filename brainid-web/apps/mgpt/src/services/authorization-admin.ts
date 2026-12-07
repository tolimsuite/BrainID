import {
  apiDelete,
  apiGet,
  apiPost,
  apiPut,
  createCrudService,
  toPage,
  unwrapPayload,
  type ApiPage
} from './http';

export interface Policy {
  id: string;
  ptype: string;
  v0: string;
  v1: string;
  v2: string;
  v3?: string;
  v4?: string;
  v5?: string;
  conditionExpr?: string;
  createdBy?: string;
  createdDate?: string;
}

export interface PolicyValues {
  ptype?: string;
  v0?: string;
  v1?: string;
  v2?: string;
  v3?: string;
  v4?: string;
  v5?: string;
  conditionExpr?: string;
}

export interface PolicyModel {
  id: string;
  name: string;
  modelText: string;
  status: number;
  isDefault: boolean;
  createdBy?: string;
  createdDate?: string;
  modifiedBy?: string;
  modifiedDate?: string;
}

export interface PolicyModelValues {
  name?: string;
  modelText?: string;
  status?: number;
  isDefault?: boolean;
}

export interface PolicyAdapter {
  id: string;
  name: string;
  type: string;
  tableName: string;
  status: number;
  createdBy?: string;
  createdDate?: string;
}

export interface PolicyAdapterValues {
  name?: string;
  type?: string;
  tableName?: string;
  status?: number;
}

export interface UserGrant {
  id: string;
  userId: string;
  appId: string;
  orgId?: string;
  roleId: string;
  createdBy?: string;
  createdDate?: string;
}

export interface ProjectGrant {
  id: string;
  appId: string;
  orgId: string;
  roleId: string;
  createdBy?: string;
  createdDate?: string;
}

export interface OrgDomain {
  id: string;
  orgId: string;
  domain: string;
  createdBy?: string;
  createdDate?: string;
}

export interface ScopePermission {
  id: string;
  appId: string;
  scope: string;
  resourceId: string;
  permissionCode: string;
  createdBy?: string;
  createdDate?: string;
}

export interface ConsoleMember {
  id: string;
  userId: string;
  username: string;
  displayName?: string;
  role: string;
  scopeId: string;
}

export interface ConsoleMemberValues {
  userId?: string;
  role?: string;
  scopeId?: string;
}

export async function fetchPolicies(page = 1, size = 20, ptype?: string): Promise<ApiPage<Policy>> {
  return toPage<Policy>(await apiGet<unknown>('/policies', { page, size, ptype }));
}

export async function createPolicy(request: PolicyValues): Promise<Policy> {
  return unwrapPayload<Policy>(await apiPost<unknown>('/policies', request));
}

export async function deletePolicy(id: string): Promise<void> {
  await apiDelete<unknown>(`/policies/${encodeURIComponent(id)}`);
}

export async function enforcePolicy(request: {
  sub: string;
  dom: string;
  obj: string;
  act: string;
  context?: Record<string, unknown>;
}): Promise<{ allowed: boolean }> {
  return unwrapPayload<{ allowed: boolean }>(await apiPost<unknown>('/policies/enforce', request));
}

export async function fetchPolicyRoles(subject: string): Promise<unknown> {
  return unwrapPayload(await apiGet<unknown>('/policies/roles', { subject }));
}

export async function fetchPolicyObjects(subject: string, domain?: string): Promise<unknown> {
  return unwrapPayload(await apiGet<unknown>('/policies/objects', { subject, dom: domain }));
}

export async function fetchPolicyActions(
  subject: string,
  object: string,
  domain?: string
): Promise<unknown> {
  return unwrapPayload(
    await apiGet<unknown>('/policies/actions', { subject, obj: object, dom: domain })
  );
}

export const policyModels = createCrudService<PolicyModel, PolicyModelValues>('/policy-models');
export const policyAdapters = createCrudService<PolicyAdapter, PolicyAdapterValues>(
  '/policy-adapters'
);

export async function validatePolicyModel(id: string): Promise<{
  id: string;
  valid: boolean;
  detail?: string;
}> {
  return unwrapPayload<{ id: string; valid: boolean; detail?: string }>(
    await apiPost<unknown>(`/policy-models/${encodeURIComponent(id)}/validate`)
  );
}

export async function fetchUserGrants(
  page = 1,
  size = 20,
  filter: { userId?: string; appId?: string } = {}
): Promise<ApiPage<UserGrant>> {
  return toPage<UserGrant>(await apiGet<unknown>('/grants/user-grants', { page, size, ...filter }));
}

export async function createUserGrant(request: {
  userId: string;
  appId: string;
  roleId: string;
  orgId?: string;
}): Promise<UserGrant> {
  return unwrapPayload<UserGrant>(await apiPost<unknown>('/grants/user-grants', request));
}

export async function deleteUserGrant(id: string): Promise<void> {
  await apiDelete<unknown>(`/grants/user-grants/${encodeURIComponent(id)}`);
}

export async function fetchProjectGrants(
  page = 1,
  size = 20,
  filter: { appId?: string; orgId?: string } = {}
): Promise<ApiPage<ProjectGrant>> {
  return toPage<ProjectGrant>(
    await apiGet<unknown>('/grants/project-grants', { page, size, ...filter })
  );
}

export async function createProjectGrant(request: {
  appId: string;
  orgId: string;
  roleId: string;
}): Promise<ProjectGrant> {
  return unwrapPayload<ProjectGrant>(await apiPost<unknown>('/grants/project-grants', request));
}

export async function deleteProjectGrant(id: string): Promise<void> {
  await apiDelete<unknown>(`/grants/project-grants/${encodeURIComponent(id)}`);
}

export const orgDomains = createCrudService<OrgDomain>('/orgs/domains');

export async function fetchScopePermissions(
  page = 1,
  size = 20,
  filter: { appId?: string; scope?: string } = {}
): Promise<ApiPage<ScopePermission>> {
  return toPage<ScopePermission>(await apiGet<unknown>('/oauth-scopes', { page, size, ...filter }));
}

export async function createScopePermission(request: {
  appId: string;
  scope: string;
  resourceId: string;
  permissionCode: string;
}): Promise<ScopePermission> {
  return unwrapPayload<ScopePermission>(await apiPost<unknown>('/oauth-scopes', request));
}

export async function deleteScopePermission(id: string): Promise<void> {
  await apiDelete<unknown>(`/oauth-scopes/${encodeURIComponent(id)}`);
}

export async function fetchConsoleMembers(page = 1, size = 20): Promise<ApiPage<ConsoleMember>> {
  return toPage<ConsoleMember>(await apiGet<unknown>('/policies/console-members', { page, size }));
}

export async function createConsoleMember(request: ConsoleMemberValues): Promise<ConsoleMember> {
  return unwrapPayload<ConsoleMember>(await apiPost<unknown>('/policies/console-members', request));
}

export async function deleteConsoleMember(member: ConsoleMember): Promise<void> {
  await apiDelete<unknown>('/policies/console-members', {
    userId: member.userId,
    role: member.role,
    scopeId: member.scopeId
  });
}

export interface PermissionMapping {
  id: string;
  appId: string;
  groupId?: string;
  roleId?: string;
  resourceId: string;
  status?: number;
}

export async function fetchGroupPermissions(
  appId: string,
  groupId: string
): Promise<PermissionMapping[]> {
  return (
    unwrapPayload<PermissionMapping[]>(
      await apiGet<unknown>('/permissions/permission/get', { appId, groupId })
    ) ?? []
  );
}

export async function updateGroupPermissions(
  appId: string,
  groupId: string,
  resourceIds: string[]
): Promise<void> {
  await apiPut<unknown>('/permissions/permission/update', {
    appId,
    groupId,
    resourceId: resourceIds.join(',')
  });
}

export async function fetchRolePermissions(
  appId: string,
  roleId: string
): Promise<PermissionMapping[]> {
  return (
    unwrapPayload<PermissionMapping[]>(
      await apiGet<unknown>('/permissions/permissionRole/get', { appId, roleId })
    ) ?? []
  );
}

export async function updateRolePermissions(
  appId: string,
  roleId: string,
  resourceIds: string[]
): Promise<void> {
  await apiPut<unknown>('/permissions/permissionRole/update', {
    appId,
    roleId,
    resourceId: resourceIds.join(',')
  });
}
