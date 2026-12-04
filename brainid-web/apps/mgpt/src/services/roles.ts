import {
  RoleMembersApi,
  RolesApi,
  type PageResultRoleMemberView,
  type PageResultRoleView,
  type RoleMemberQuery,
  type RoleMemberRequest,
  type RoleMemberView,
  type RoleQuery,
  type RoleView
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const rolesApi = new RolesApi(undefined, '', authClient.http);
const roleMembersApi = new RoleMembersApi(undefined, '', authClient.http);

export async function fetchRoles(query: RoleQuery): Promise<PageResultRoleView> {
  return unwrap((await rolesApi.getPermissionsRolesFetch({ query, currentUser: {} })).data);
}

export async function createRole(role: RoleView): Promise<void> {
  unwrap((await rolesApi.postPermissionsRolesAdd({ currentUser: {}, roleView: role })).data);
}

export async function updateRole(role: RoleView): Promise<void> {
  unwrap((await rolesApi.putPermissionsRolesUpdate({ currentUser: {}, roleView: role })).data);
}

export async function deleteRoles(ids: string[]): Promise<void> {
  unwrap((await rolesApi.deletePermissionsRolesDelete({ ids, currentUser: {} })).data);
}

export async function fetchRoleMembers(query: RoleMemberQuery): Promise<PageResultRoleMemberView> {
  return unwrap(
    (await roleMembersApi.getPermissionsRolemembersFetch({ query, currentUser: {} })).data
  );
}

export async function fetchRoleMembersNotInRole(
  query: RoleMemberQuery
): Promise<PageResultRoleMemberView> {
  return unwrap(
    (
      await roleMembersApi.getPermissionsRolemembersMemberNotInRole({
        query,
        currentUser: {}
      })
    ).data
  );
}

export async function addRoleMembers(request: RoleMemberRequest): Promise<void> {
  unwrap(
    (
      await roleMembersApi.postPermissionsRolemembersAdd({
        currentUser: {},
        roleMemberRequest: request
      })
    ).data
  );
}

export async function deleteRoleMembers(ids: string[]): Promise<void> {
  unwrap((await roleMembersApi.deletePermissionsRolemembersDelete({ ids, currentUser: {} })).data);
}

export type { RoleMemberView };
