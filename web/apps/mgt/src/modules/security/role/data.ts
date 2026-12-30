import type { AdminRoleResult } from '@brainid/api-client';

export type Role = AdminRoleResult;

export interface RoleListQuery {
  current?: number;
  pageSize?: number;
  name?: string;
}

export interface RoleFormValues {
  name?: string;
  code?: string;
  description?: string;
  permissionCodes?: string[];
}

export function isSuperAdminRole(role: AdminRoleResult): boolean {
  return role.id === 'builtin-super-admin' || (Boolean(role.builtin) && role.code === 'super_admin');
}
