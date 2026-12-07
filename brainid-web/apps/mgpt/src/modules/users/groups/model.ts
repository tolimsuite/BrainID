import type { GroupView } from '@brainid/api-client';

export const PAGE_SIZES = [10, 20, 50];
export const STATUS_ACTIVE = 1;
export const STATUS_DISABLED = 4;

export const GROUP_CATEGORY_STATIC = 'static';
export const GROUP_CATEGORY_DYNAMIC = 'dynamic';

export interface GroupFormState {
  id?: string;
  groupCode: string;
  groupName: string;
  category: string;
  parentId: string;
  orgIds: string[];
  description: string;
  status: string;
}

export function emptyGroupForm(): GroupFormState {
  return {
    groupCode: '',
    groupName: '',
    category: GROUP_CATEGORY_STATIC,
    parentId: '',
    orgIds: [],
    description: '',
    status: String(STATUS_ACTIVE)
  };
}

export function toGroupForm(group: GroupView): GroupFormState {
  return {
    id: group.id,
    groupCode: group.groupCode ?? '',
    groupName: group.groupName ?? '',
    category: group.category || GROUP_CATEGORY_STATIC,
    parentId: group.parentId ?? '',
    orgIds: (group.orgIdsList ?? '')
      .split(',')
      .map((value) => value.trim())
      .filter(Boolean),
    description: group.description ?? '',
    status: String(group.status ?? STATUS_ACTIVE)
  };
}

export function buildGroupPayload(form: GroupFormState): GroupView {
  return {
    id: form.id,
    groupCode: form.groupCode.trim() || undefined,
    groupName: form.groupName.trim(),
    category: form.category,
    parentId: form.parentId,
    orgIdsList: form.orgIds.join(','),
    description: form.description.trim() || undefined,
    status: Number(form.status)
  };
}
