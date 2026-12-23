import { Cascader } from 'antd';
import type { CascaderProps, DefaultOptionType } from 'antd/es/cascader';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

export interface OrgCascaderProps
  extends Omit<
    CascaderProps<DefaultOptionType, 'id', false>,
    'options' | 'loadData' | 'fieldNames' | 'changeOnSelect' | 'multiple'
  > {
  fetchRoot: () => Promise<DefaultOptionType | undefined>;
  fetchChildren: (id: string) => Promise<DefaultOptionType[]>;
}

function asExpandable(node: DefaultOptionType): DefaultOptionType {
  return node.children === undefined && node.isLeaf === undefined
    ? { ...node, isLeaf: false }
    : node;
}

export const OrgCascader = ({ fetchRoot, fetchChildren, ...rest }: OrgCascaderProps): ReactElement => {
  const [options, setOptions] = useState<DefaultOptionType[]>();

  useEffect(() => {
    let active = true;
    void fetchRoot().then((root) => {
      if (active && root) {
        setOptions([asExpandable(root)]);
      }
    });
    return () => {
      active = false;
    };
  }, [fetchRoot]);

  const loadData = async (selectedOptions: DefaultOptionType[]): Promise<void> => {
    const target = selectedOptions[selectedOptions.length - 1];
    if (!target) {
      return;
    }
    target.loading = true;
    setOptions((current) => (current ? [...current] : current));
    try {
      const children = await fetchChildren(target.id);
      target.children = children.map(asExpandable);
      if (children.length === 0) {
        target.isLeaf = true;
      }
    } finally {
      target.loading = false;
      setOptions((current) => (current ? [...current] : current));
    }
  };

  return (
    <Cascader
      fieldNames={{ value: 'id', label: 'name' }}
      options={options}
      loadData={loadData}
      changeOnSelect
      {...rest}
    />
  );
};

export default OrgCascader;
