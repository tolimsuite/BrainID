import { authClient } from '../utils/client';
import { API_PREFIX, apiGet, apiPost, apiPut, unwrapPayload } from './http';

export interface UserMergeResult {
  targetUserId: string;
  sourceUserId: string;
  socialProviderConflicts?: string[];
  socialBindingsMoved: number;
  passkeysMoved: number;
  roleMembershipsMoved: number;
  roleMembershipConflicts: number;
  groupMembershipsMoved: number;
  groupMembershipConflicts: number;
  tagsMoved: number;
  tagConflicts: number;
}

export async function mergeUsers(
  targetUserId: string,
  sourceUserId: string
): Promise<UserMergeResult> {
  return unwrapPayload<UserMergeResult>(
    await apiPost<unknown>(`/users/${encodeURIComponent(targetUserId)}/merge`, { sourceUserId })
  );
}

export async function updateUserAuthnType(userId: string, authnType: number): Promise<void> {
  await apiPut<unknown>('/users/updateAuthnType', { id: userId, authnType });
}

export async function importOrganizations(file: File, updateExist: boolean): Promise<void> {
  const form = new FormData();
  form.append('excelFile', file);
  form.append('updateExist', updateExist ? 'true' : 'false');
  await authClient.http.post(`${API_PREFIX}/orgs/import`, form);
}

export async function lookupUserById(id: string): Promise<unknown> {
  return unwrapPayload(await apiGet<unknown>(`/users/get/${encodeURIComponent(id)}`));
}

export async function lookupUserByUsername(username: string): Promise<unknown> {
  return unwrapPayload(
    await apiGet<unknown>(`/users/getByUsername/${encodeURIComponent(username)}`)
  );
}

export async function lookupOrganization(id: string): Promise<unknown> {
  return unwrapPayload(await apiGet<unknown>(`/orgs/get/${encodeURIComponent(id)}`));
}

export async function lookupGroup(id: string): Promise<unknown> {
  return unwrapPayload(await apiGet<unknown>(`/access/groups/get/${encodeURIComponent(id)}`));
}

export async function lookupRoleChain(id: string): Promise<unknown> {
  return unwrapPayload(await apiGet<unknown>(`/permissions/roles/chain/${encodeURIComponent(id)}`));
}

export async function lookupEffectiveRoles(userId: string): Promise<unknown> {
  return unwrapPayload(await apiGet<unknown>('/permissions/roles/effective', { userId }));
}

export async function lookupResourceTree(appId?: string): Promise<unknown> {
  return unwrapPayload(await apiGet<unknown>('/permissions/resources/tree', { appId }));
}

export async function lookupGroupTree(): Promise<unknown> {
  return unwrapPayload(await apiGet<unknown>('/access/groups/tree'));
}

export async function lookupSessionPolicy(): Promise<unknown> {
  return unwrapPayload(await apiGet<unknown>('/access/session/policy'));
}

export async function addMemberToGroups(username: string, groupIds: string[]): Promise<void> {
  await apiPost<unknown>('/access/groupmembers/addMember2Groups', {
    username,
    groupId: groupIds.join(',')
  });
}

export async function addMemberToRoles(
  username: string,
  roleIds: string[],
  roleNames: string[]
): Promise<void> {
  await apiPost<unknown>('/permissions/rolemembers/addMember2Roles', {
    username,
    roleId: roleIds.join(','),
    roleName: roleNames.join(',')
  });
}

export async function lookupGroupMembersIn(groupId: string): Promise<unknown> {
  return unwrapPayload(
    await apiGet<unknown>('/access/groupmembers/memberIn', {
      groupId,
      pageNumber: 1,
      pageSize: 50
    })
  );
}

export async function lookupGroupsWithoutMember(): Promise<unknown> {
  return unwrapPayload(
    await apiGet<unknown>('/access/groupmembers/noMember', {
      pageNumber: 1,
      pageSize: 50
    })
  );
}

export async function lookupRoleMembersIn(roleId: string): Promise<unknown> {
  return unwrapPayload(
    await apiGet<unknown>('/permissions/rolemembers/memberInRole', {
      roleId,
      pageNumber: 1,
      pageSize: 50
    })
  );
}

export async function lookupRoleMemberCount(roleId: string): Promise<unknown> {
  return unwrapPayload(await apiGet<unknown>('/permissions/rolemembers/count', { roleId }));
}

export async function lookupRolesWithoutMember(): Promise<unknown> {
  return unwrapPayload(
    await apiGet<unknown>('/permissions/rolemembers/rolesNoMember', {
      pageNumber: 1,
      pageSize: 50
    })
  );
}

export async function lookupGroupsInRole(roleId: string): Promise<unknown> {
  return unwrapPayload(
    await apiGet<unknown>('/permissions/rolemembers/groupsInRole', {
      roleId,
      pageNumber: 1,
      pageSize: 50
    })
  );
}
