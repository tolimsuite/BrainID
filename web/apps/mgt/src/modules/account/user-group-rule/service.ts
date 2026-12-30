import { apiClient } from '@brainid/api-client';
import type { OrgTreeNode, PositionOption } from '@brainid/site-ui';

import { getUserGroupList } from '../user-list/requests';

export interface RuleUserGroupOption {
  id: string;
  name: string;
}

export async function fetchRuleOrganizationRoot(): Promise<OrgTreeNode | undefined> {
  const { data } = await apiClient.organization.mgtOrganizationGetRootOrganization();
  if (!data.success || !data.result) {
    return undefined;
  }
  return {
    id: data.result.id ?? '',
    name: data.result.name ?? '',
    isLeaf: data.result.isLeaf
  };
}

export async function fetchRuleOrganizationChildren(id: string): Promise<OrgTreeNode[]> {
  const { data } = await apiClient.organization.mgtOrganizationGetChildOrganization({
    parentId: id
  });
  if (!data.success) {
    return [];
  }
  return (data.result ?? []).map((organization) => ({
    id: organization.id ?? '',
    name: organization.name ?? '',
    isLeaf: organization.isLeaf
  }));
}

export async function fetchRuleUserGroupOptions(): Promise<RuleUserGroupOption[]> {
  const options: RuleUserGroupOption[] = [];
  const pageSize = 200;
  let current = 1;
  for (;;) {
    const page = await getUserGroupList({ current, pageSize });
    const list = page.list ?? [];
    for (const group of list) {
      if (group.id) {
        options.push({ id: group.id, name: group.name ?? group.code ?? group.id });
      }
    }
    const total = page.pagination?.total;
    if (list.length < pageSize || (total !== undefined && options.length >= total)) {
      break;
    }
    current += 1;
  }
  return options;
}

export async function fetchRulePositionOptions(): Promise<PositionOption[]> {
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
