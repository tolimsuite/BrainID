import { DownOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { updateTreeData } from '@brainid/site-utils';
import type { TreeDataNode } from '@brainid/site-utils';
import { DrawerForm } from '@ant-design/pro-components';
import { Alert, App, Spin, Tree } from 'antd';
import { useEffect, useState } from 'react';
import type { Key, ReactElement } from 'react';

import { getChildOrganization, getRootOrganization } from '../../requests';

export interface MoveOrganizationProps {
  id: string;
  visible?: boolean;
  onCancel: () => void;
  onFinish: (keys: string) => Promise<boolean | void>;
}

export const MoveOrganization = ({
  id,
  visible,
  onCancel,
  onFinish
}: MoveOrganizationProps): ReactElement => {
  const t = useTranslation();
  const { message } = App.useApp();
  const [loading, setLoading] = useState(false);
  const [organizationData, setOrganizationData] = useState<TreeDataNode[]>([]);
  const [expandedKeys, setExpandedKeys] = useState<Key[]>([]);
  const [loadedKeys, setLoadedKeys] = useState<Key[]>([]);
  const [selectedKeys, setSelectedKeys] = useState<Key[]>([]);
  const [autoExpandParent, setAutoExpandParent] = useState(false);

  const getRootOrganizationData = async (): Promise<void> => {
    setLoading(true);
    try {
      const root = await getRootOrganization();
      if (root) {
        const node: TreeDataNode = { id: root.id ?? '', name: root.name ?? '', isLeaf: root.isLeaf };
        setOrganizationData([node]);
        setLoadedKeys([]);
        setExpandedKeys([node.id]);
        setSelectedKeys([node.id]);
        setAutoExpandParent(true);
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (visible) {
      void getRootOrganizationData();
    }
  }, [visible]);

  const loadData = async (node: TreeDataNode): Promise<void> => {
    if (node.id === id) {
      return Promise.resolve();
    }
    setLoading(true);
    try {
      const children = await getChildOrganization(node.id);
      const nodes = children.map(
        (child): TreeDataNode => ({
          id: child.id ?? '',
          name: child.name ?? '',
          isLeaf: child.isLeaf
        })
      );
      setOrganizationData((origin) => updateTreeData(origin, node.id, nodes, id));
    } finally {
      setLoading(false);
    }
    return Promise.resolve();
  };

  return (
    <DrawerForm
      preserve={false}
      drawerProps={{
        maskClosable: true,
        destroyOnHidden: true,
        onClose: () => {
          setOrganizationData([]);
          onCancel();
        }
      }}
      onFinish={async () => {
        if (selectedKeys.length > 0) {
          return await onFinish(String(selectedKeys[0]));
        }
        message.warning(t('pages.account.user_list.organization.move_drawer.on_finish.message'));
        return false;
      }}
      title={t('pages.account.user_list.organization.move_drawer')}
      width={530}
      open={visible}
    >
      <Alert
        banner
        type="info"
        message={t('pages.account.user_list.organization.move_drawer.alert.message')}
      />
      <br />
      <Spin spinning={loading}>
        <Tree<TreeDataNode>
          blockNode
          fieldNames={{ key: 'id', title: 'name' }}
          showLine={{ showLeafIcon: false }}
          switcherIcon={<DownOutlined className="ant-tree-switcher-icon" />}
          loadData={loadData}
          loadedKeys={loadedKeys}
          onLoad={setLoadedKeys}
          selectedKeys={selectedKeys}
          treeData={organizationData}
          onExpand={(keys) => {
            setExpandedKeys(keys);
            setAutoExpandParent(false);
          }}
          expandedKeys={expandedKeys}
          autoExpandParent={autoExpandParent}
          onSelect={(keys) => {
            setSelectedKeys(keys);
          }}
        />
      </Spin>
    </DrawerForm>
  );
};

export default MoveOrganization;
