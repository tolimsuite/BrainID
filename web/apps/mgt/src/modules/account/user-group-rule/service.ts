import { apiClient } from '@brainid/api-client';
import type { OrgTreeNode } from '@brainid/site-ui';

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
