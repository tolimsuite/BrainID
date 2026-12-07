import type { RoleMemberView, RoleView } from '@brainid/api-client';

export const PAGE_SIZES = [10, 20, 50];

export const STATUS_ACTIVE = 1;
export const STATUS_DISABLED = 4;
export const STATUS_ALL = 'all';

export type FormState = {
  id?: string;
  roleCode: string;
  roleName: string;
  description: string;
  status: string;
};

export function emptyForm(): FormState {
  return {
    roleCode: '',
    roleName: '',
    description: '',
    status: String(STATUS_ACTIVE)
  };
}

export function toForm(role: RoleView): FormState {
  return {
    id: role.id,
    roleCode: role.roleCode ?? '',
    roleName: role.roleName ?? '',
    description: role.description ?? '',
    status: String(role.status ?? STATUS_ACTIVE)
  };
}

export function roleMemberName(member: RoleMemberView): string {
  return member.memberName || member.username || member.memberId || '';
}
