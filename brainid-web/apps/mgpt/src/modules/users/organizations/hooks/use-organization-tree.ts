import { useMemo, useState } from 'react';

import type { OrganizationView, TreeNodeView } from '@brainid/api-client';

import {
  buildDepthByOrgId,
  buildParentByOrgId,
  buildRowsByParent,
  hiddenOrganizationIds
} from '../model';

export function useOrganizationTree(rows: OrganizationView[], treeNodes: TreeNodeView[]) {
  const [collapsedKeys, setCollapsedKeys] = useState<Set<string>>(() => new Set());

  const parentByOrgId = useMemo(() => buildParentByOrgId(treeNodes), [treeNodes]);

  const depthByOrgId = useMemo(
    () => buildDepthByOrgId(parentByOrgId, treeNodes, rows),
    [parentByOrgId, rows, treeNodes]
  );

  const rowsByParent = useMemo(() => buildRowsByParent(rows), [rows]);

  const hiddenOrgIds = useMemo(
    () => hiddenOrganizationIds(collapsedKeys, rowsByParent),
    [collapsedKeys, rowsByParent]
  );

  const visibleRows = useMemo(
    () => rows.filter((organization) => !organization.id || !hiddenOrgIds.has(organization.id)),
    [hiddenOrgIds, rows]
  );

  function toggleCollapsed(id: string) {
    setCollapsedKeys((current) => {
      const next = new Set(current);
      if (next.has(id)) {
        next.delete(id);
      } else {
        next.add(id);
      }
      return next;
    });
  }

  return { collapsedKeys, depthByOrgId, rowsByParent, visibleRows, toggleCollapsed };
}
