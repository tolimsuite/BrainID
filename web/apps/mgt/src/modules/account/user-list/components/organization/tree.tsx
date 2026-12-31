import {
  ApartmentOutlined,
  DeleteOutlined,
  DownCircleOutlined,
  DownOutlined,
  EditOutlined,
  MoreOutlined,
  PlusOutlined
} from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import type { TreeDataNode } from '@brainid/site-utils';
import { App, Card, Dropdown, Menu, Skeleton, Spin, Tooltip, Tree } from 'antd';
import type { MenuProps } from 'antd';
import { useEffect, useState } from 'react';
import type { Key, ReactElement, ReactNode } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import CreateOrganization from '../create-organization';
import UpdateOrganization from '../update-organization';
import { Organization } from '../../constant';
import {
  createOrganization,
  getChildOrganization,
  getRootOrganization,
  moveOrganization,
  removeOrganization,
  updateOrganization
} from '../../requests';
import MoveOrganization from './move-drawer';
import SearchTree from './search-tree';
import useStyle from './style';

const prefixCls = 'account-organization';

export interface OrgTreeProps {
  onSelect: (id: string, name: string) => void;
}

interface OrgNode extends TreeDataNode {
  name: string;
  isLeaf?: boolean;
  children?: OrgNode[];
}

export const OrganizationTree = ({ onSelect }: OrgTreeProps): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { styles } = useStyle();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('account:user:manage');
  const [initLoading, setInitLoading] = useState(true);
  const [dataLoading, setDataLoading] = useState(false);
  const [treeData, setTreeData] = useState<OrgNode[]>([]);
  const [expandedKeys, setExpandedKeys] = useState<Key[]>([]);
  const [loadedKeys, setLoadedKeys] = useState<Key[]>([]);
  const [autoExpandParent, setAutoExpandParent] = useState(true);
  const [selectedKeys, setSelectedKeys] = useState<Key[]>([]);
  const [currentSelectedNode, setCurrentSelectedNode] = useState<OrgNode>();
  const [search, setSearch] = useState('');
  const [dropdownId, setDropdownId] = useState('');
  const [addNodeFromVisible, setAddNodeFormVisible] = useState(false);
  const [editNodeModalVisible, setEditNodeModalVisible] = useState(false);
  const [moveNodeVisible, setMoveNodeVisible] = useState(false);

  const getRootOrganizationData = async (): Promise<void> => {
    setDataLoading(true);
    try {
      const root = await getRootOrganization();
      if (root) {
        const node: OrgNode = { id: root.id ?? '', name: root.name ?? '', isLeaf: root.isLeaf };
        setTreeData([node]);
        setLoadedKeys([]);
        setExpandedKeys([node.id]);
        setSelectedKeys([node.id]);
        setAutoExpandParent(true);
        onSelect(node.id, node.name);
      }
    } catch {
      setTreeData([]);
    } finally {
      setDataLoading(false);
    }
  };

  useEffect(() => {
    let active = true;
    void getRootOrganizationData().finally(() => {
      if (active) {
        setInitLoading(false);
      }
    });
    return () => {
      active = false;
    };

  }, []);

  const loadData = async (node: TreeDataNode): Promise<void> => {
    setDataLoading(true);
    try {
      const children = await getChildOrganization(node.id);
      const nodes = children.map(
        (child): OrgNode => ({
          id: child.id ?? '',
          name: child.name ?? '',
          isLeaf: child.isLeaf
        })
      );
      setTreeData((origin) =>
        origin.map(function patch(item): OrgNode {
          if (item.id === node.id) {
            return { ...item, children: nodes };
          }
          if (item.children) {
            return { ...item, children: item.children.map(patch) };
          }
          return item;
        })
      );
    } finally {
      setDataLoading(false);
    }
  };

  const openAction = (node: OrgNode, key: string): void => {
    setCurrentSelectedNode(node);
    setDropdownId('');
    if (key === 'add') {
      setAddNodeFormVisible(true);
      return;
    }
    if (key === 'update') {
      setEditNodeModalVisible(true);
      return;
    }
    if (key === 'move') {
      setMoveNodeVisible(true);
      return;
    }
    if (key === 'remove') {
      const confirmed = modal.error({
        title: t('pages.account.user_list.organization.tree.menu_items.delete_title'),
        content: t('pages.account.user_list.organization.tree.menu_items.delete_title_content'),
        okText: t('app.confirm'),
        centered: true,
        okType: 'primary',
        okCancel: true,
        cancelText: t('app.cancel'),
        onOk: async () => {
          try {
            const { success } = await removeOrganization(node.id);
            if (success) {
              message.success(t('app.delete_success'));
              await getRootOrganizationData();
            }
          } catch {
            message.error(t('app.operation_failed'));
          }
          confirmed.destroy();
        }
      });
    }
  };

  const actionLabel = (node: OrgNode, key: string, icon: ReactNode, label: string): ReactNode => (
    <div className={styles}>
      <div
        className={`${prefixCls}-item-action`}
        onClick={() => {
          openAction(node, key);
        }}
      >
        {icon}
        <span className={`${prefixCls}-item-action-text`}>{label}</span>
      </div>
    </div>
  );

  const optionsRender = (node: OrgNode): ReactNode => {
    if (!canManage) {
      return null;
    }
    const menuItems = (): MenuProps['items'] => {
      const items: MenuProps['items'] = [
        {
          key: 'update',
          label: actionLabel(
            node,
            'update',
            <EditOutlined />,
            t('pages.account.user_list.organization.tree.menu_items.update')
          )
        },
        {
          key: 'move',
          label: actionLabel(
            node,
            'move',
            <DownCircleOutlined />,
            t('pages.account.user_list.organization.tree.menu_items.move')
          )
        },
        {
          key: 'remove',
          label: actionLabel(
            node,
            'remove',
            <DeleteOutlined />,
            t('pages.account.user_list.organization.tree.menu_items.delete')
          )
        }
      ];
      const addItem: MenuProps['items'] = [
        {
          key: 'add',
          label: actionLabel(
            node,
            'add',
            <PlusOutlined />,
            t('pages.account.user_list.organization.tree.menu_items.add')
          )
        }
      ];
      if (node.id !== Organization.root) {
        return [...addItem, ...items];
      }
      return addItem;
    };
    return (
      <Dropdown
        open={node.id === dropdownId}
        placement="bottom"
        trigger={['click', 'contextMenu']}
        popupRender={() => (
          <div className={styles}>
            <Menu
              className={`${prefixCls}-dropdown`}
              items={menuItems()}
              onClick={({ domEvent }) => {
                domEvent.stopPropagation();
              }}
              onMouseLeave={(event) => {
                event.stopPropagation();
                setDropdownId('');
              }}
            />
          </div>
        )}
      >
        <span
          className={`${prefixCls}-dropdown-more`}
          onClick={(event) => {
            event.stopPropagation();
            setDropdownId(node.id);
          }}
        >
          <MoreOutlined />
        </span>
      </Dropdown>
    );
  };

  const handleTitleRender = (node: OrgNode): ReactNode => (
    <div className={`${prefixCls}-item`}>
      <div className={`${prefixCls}-item-title`}>
        {node.isLeaf ? <></> : <ApartmentOutlined style={{ marginRight: 5 }} />}
        <Tooltip title={node.name} placement="topLeft">
          <span>{node.name}</span>
        </Tooltip>
      </div>
      {optionsRender(node)}
    </div>
  );

  return (
    <div className={styles}>
      <Card
        className={prefixCls}
        variant="borderless"
        style={{ height: 'calc(100vh - 200px)', overflow: 'auto' }}
      >
        <Skeleton loading={initLoading} paragraph={{ rows: 5 }}>
          <Spin spinning={dataLoading}>
            <SearchTree
              handleTitleRender={handleTitleRender}
              onSearchChange={async (keyword) => {
                if (!keyword) {
                  await getRootOrganizationData();
                }
                setSearch(keyword);
              }}
              onSelect={(id, name) => {
                setSelectedKeys([id]);
                onSelect(id, name);
              }}
            />
            {!search && (
              <div className={`${prefixCls}-tree`}>
                <Tree<OrgNode>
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
            )}
          </Spin>
        </Skeleton>
        <CreateOrganization
          visible={addNodeFromVisible}
          currentNode={currentSelectedNode}
          onCancel={() => setAddNodeFormVisible(false)}
          onFinish={async (formData) => {
            try {
              const { success } = await createOrganization({
                parentId: formData.parentId as string,
                name: formData.name as string,
                code: formData.code,
                type: formData.type as 'group' | 'company' | 'department' | 'unit',
                order: formData.order !== undefined ? String(formData.order) : undefined,
                desc: formData.desc,
                customFields: formData.customFields
              });
              if (success) {
                message.success(t('app.create_success'));
                setAddNodeFormVisible(false);
                await getRootOrganizationData();
                return true;
              }
              message.error(t('app.operation_failed'));
            } catch {
              message.error(t('app.operation_failed'));
            }
            return false;
          }}
        />
        {currentSelectedNode && (
          <UpdateOrganization
            visible={editNodeModalVisible}
            currentNode={currentSelectedNode.id}
            onCancel={() => setEditNodeModalVisible(false)}
            onFinish={async (formData) => {
              try {
                const { success } = await updateOrganization({
                  id: formData.id,
                  name: formData.name as string,
                  type: formData.type as 'group' | 'company' | 'department' | 'unit',
                  order: formData.order !== undefined ? String(formData.order) : undefined,
                  desc: formData.desc,
                  customFields: formData.customFields
                });
                if (success) {
                  message.success(t('app.edit_success'));
                  setEditNodeModalVisible(false);
                  await getRootOrganizationData();
                  return true;
                }
                message.error(t('app.operation_failed'));
              } catch {
                message.error(t('app.operation_failed'));
              }
              return false;
            }}
          />
        )}
        {currentSelectedNode && (
          <MoveOrganization
            id={currentSelectedNode.id}
            visible={moveNodeVisible}
            onCancel={() => setMoveNodeVisible(false)}
            onFinish={async (key) => {
              const { success } = await moveOrganization(currentSelectedNode.id, key);
              if (success) {
                setMoveNodeVisible(false);
                message.success(t('app.operation_success'));
                await getRootOrganizationData();
                return true;
              }
              return false;
            }}
          />
        )}
      </Card>
    </div>
  );
};

export default OrganizationTree;
