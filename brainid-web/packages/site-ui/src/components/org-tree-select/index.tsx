import { updateTreeData } from '@brainid/site-utils';
import type { TreeDataNode } from '@brainid/site-utils';
import { TreeSelect } from 'antd';
import type { TreeSelectProps } from 'antd/es/tree-select';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

const { SHOW_ALL } = TreeSelect;

export interface OrgTreeNode extends TreeDataNode {
  name: string;
}

export interface OrgTreeSelectProps
  extends Omit<TreeSelectProps, 'loadData' | 'treeData' | 'loading'> {
  fetchRoot: () => Promise<OrgTreeNode | undefined>;
  fetchChildren: (id: string) => Promise<OrgTreeNode[]>;
  checkable?: boolean;
}

export const OrgTreeSelect = ({
  fetchRoot,
  fetchChildren,
  checkable = true,
  ...rest
}: OrgTreeSelectProps): ReactElement => {
  const [loading, setLoading] = useState(false);
  const [treeData, setTreeData] = useState<OrgTreeNode[]>([]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    void fetchRoot()
      .then((root) => {
        if (active && root) {
          setTreeData([root]);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [fetchRoot]);

  const loadData: NonNullable<TreeSelectProps['loadData']> = async (node) => {
    const key = String(node.key);
    setLoading(true);
    try {
      const children = await fetchChildren(key);
      setTreeData((origin) => updateTreeData(origin, key, children));
    } finally {
      setLoading(false);
    }
  };

  return (
    <TreeSelect
      fieldNames={{ value: 'id', label: 'name' }}
      loadData={loadData}
      loading={loading}
      treeData={treeData}
      treeCheckable={checkable}
      showCheckedStrategy={checkable ? SHOW_ALL : undefined}
      treeCheckStrictly={checkable}
      {...rest}
    />
  );
};

export default OrgTreeSelect;
