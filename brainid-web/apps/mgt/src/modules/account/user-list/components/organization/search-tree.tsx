import { DownOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { getTreeAllKeys, updateTreeData } from '@brainid/site-utils';
import type { TreeDataNode } from '@brainid/site-utils';
import { Empty, Input, Spin, Tree } from 'antd';
import { useState } from 'react';
import type { Key, ReactElement, ReactNode } from 'react';

import { getChildOrganization, getSearchOrganizationTree } from '../../requests';
import useStyle from './style';

const prefixCls = 'account-organization';
const { Search } = Input;

interface SearchNode extends TreeDataNode {
  name: string;
  isLeaf?: boolean;
  children?: SearchNode[];
}

export interface SearchTreeProps {
  handleTitleRender: (node: SearchNode) => ReactNode;
  onSearchChange: (keyword: string) => void;
  onSelect: (id: string, name: string) => void;
}

export const SearchTree = ({
  handleTitleRender,
  onSearchChange,
  onSelect
}: SearchTreeProps): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyle();
  const [treeData, setTreeData] = useState<SearchNode[]>([]);
  const [expandedKeys, setExpandedKeys] = useState<Key[]>([]);
  const [loadedKeys, setLoadedKeys] = useState<Key[]>([]);
  const [autoExpandParent, setAutoExpandParent] = useState(true);
  const [selectedKeys, setSelectedKeys] = useState<Key[]>([]);
  const [loading, setLoading] = useState(false);
  const [search, setSearch] = useState(false);

  const searchOrganizationTree = async (keyword: string): Promise<void> => {
    const result = await getSearchOrganizationTree(keyword);
    const nodes = result.map(
      function convert(node): SearchNode {
        return {
          id: node.id ?? '',
          name: node.name ?? '',
          isLeaf: node.isLeaf,
          children: node.children?.map(convert)
        };
      }
    );
    setTreeData(nodes);
    setAutoExpandParent(true);
    setExpandedKeys(getTreeAllKeys(nodes));
  };

  const loadData = async (node: TreeDataNode): Promise<void> => {
    setLoading(true);
    try {
      const children = await getChildOrganization(node.id);
      const nodes = children.map(
        (child): SearchNode => ({
          id: child.id ?? '',
          name: child.name ?? '',
          isLeaf: child.isLeaf
        })
      );
      setTreeData((origin) => updateTreeData(origin, node.id, nodes));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className={styles}>
      <div className={prefixCls}>
        <Spin spinning={loading}>
          <Search
            allowClear
            placeholder={t('pages.account.user_list.organization.search_tree.search.placeholder')}
            onSearch={(value) => {
              const keyword = value.trim();
              if (keyword) {
                setLoading(true);
                setSearch(true);
                onSearchChange(keyword);
                void searchOrganizationTree(keyword).finally(() => {
                  setLoading(false);
                });
                return;
              }
              setSearch(false);
              onSearchChange('');
            }}
          />
          {search && treeData.length > 0 ? (
            <div className={`${prefixCls}-tree`}>
              <Tree<SearchNode>
                blockNode
                fieldNames={{ key: 'id', title: 'name' }}
                treeData={treeData}
                titleRender={handleTitleRender}
                loadData={loadData}
                showLine={{ showLeafIcon: false }}
                switcherIcon={<DownOutlined className="ant-tree-switcher-icon" />}
                selectedKeys={selectedKeys}
                loadedKeys={loadedKeys}
                onLoad={setLoadedKeys}
                onSelect={(keys, info) => {
                  setSelectedKeys(keys);
                  onSelect(info.node.id, info.node.name);
                }}
                onExpand={(keys) => {
                  setExpandedKeys(keys);
                  setAutoExpandParent(false);
                }}
                expandedKeys={expandedKeys}
                autoExpandParent={autoExpandParent}
              />
            </div>
          ) : (
            search &&
            !loading &&
            treeData.length === 0 && (
              <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} imageStyle={{ height: 60 }} />
            )
          )}
        </Spin>
      </div>
    </div>
  );
};

export default SearchTree;
