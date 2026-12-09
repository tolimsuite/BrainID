import type { OrganizationNode } from "@brainid/api-client";

export type StatusFilter = "all" | "normal" | "disabled" | "inherit";
export type OrganizationStatusValue = "normal" | "disabled" | "inherit";

export interface OrganizationFilters {
  code: string;
  name: string;
  status: StatusFilter;
}

export const DEFAULT_FILTERS: OrganizationFilters = {
  code: "",
  name: "",
  status: "all"
};

export function flattenTree(nodes: OrganizationNode[]): OrganizationNode[] {
  return nodes.flatMap((node) => [node, ...flattenTree(node.children)]);
}

export function findOrganization(
  nodes: OrganizationNode[],
  id: string
): OrganizationNode | undefined {
  for (const node of nodes) {
    if (node.id === id) {
      return node;
    }
    const found = findOrganization(node.children, id);
    if (found) {
      return found;
    }
  }
  return undefined;
}

export function siblingsOf(
  nodes: OrganizationNode[],
  parentId: string | null
): OrganizationNode[] {
  if (parentId === null) {
    return nodes;
  }
  return findOrganization(nodes, parentId)?.children ?? [];
}