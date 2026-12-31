import { ExclamationCircleFilled, PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Space } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { useAdministratorPermission } from '@/components/administrator-permission';

import CreateModal from './components/create-modal';
import UpdateModal from './components/update-modal';
import type { AppGroupListRow } from './service';
import { createAppGroup, getAppGroupList, removeAppGroup, updateAppGroup } from './service';

export const AppGroup = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const { hasPermission } = useAdministratorPermission();
  const canManage = hasPermission('app:manage');
  const actionRef = useRef<ActionType>(undefined);
  const [createModalOpen, setCreateModalOpen] = useState(false);
  const [updateModalOpen, setUpdateModalOpen] = useState(false);
  const [id, setId] = useState<string>();

  const columns: ProColumns<AppGroupListRow>[] = [
    {
      title: t('pages.app_group.list.column.name'),
      dataIndex: 'name',
      fixed: 'left'
    },
    {
      title: t('pages.app_group.list.column.code'),
      dataIndex: 'code',
      search: false
    },
    {
      title: t('pages.app_group.list.column.app_count'),
      dataIndex: 'appCount',
      search: false
    },
    {
      title: t('pages.app_group.list.column.option'),
      valueType: 'option',
      key: 'option',
      width: 110,
      align: 'center',
      render: (_, record) => {
        if (!canManage) {
          return '-';
        }
        return (
        <Space>
          <a
            key="editable"
            onClick={() => {
              setId(record.id);
              setUpdateModalOpen(true);
            }}
           href="#" onClickCapture={(event) => event.preventDefault()}>
            {t('app.update')}
          </a>
          <a
            key="remove"
            style={{ color: 'red' }}
            onClick={() => {
              const confirmed = modal.error({
                centered: true,
                title: t('pages.app_group.list.actions.delete.title'),
                icon: <ExclamationCircleFilled />,
                content: t('pages.app_group.list.actions.delete.content'),
                okText: t('app.confirm'),
                okType: 'primary',
                okCancel: true,
                cancelText: t('app.cancel'),
                onOk: async () => {
                  const { success } = await removeAppGroup(record.id ?? '');
                  if (success) {
                    message.success(t('app.operation_success'));
                    confirmed.destroy();
                    actionRef.current?.reload();
                  }
                }
              });
            }}
           href="#" onClickCapture={(event) => event.preventDefault()}>
            {t('app.delete')}
          </a>
        </Space>
        );
      }
    }
  ];

  return (
    <PageContainer content={t('pages.app_group.list.desc')}>
      <ProTable<AppGroupListRow>
        columns={columns}
        actionRef={actionRef}
        request={async (params) => {
          const { list, total } = await getAppGroupList({
            current: params.current,
            pageSize: params.pageSize,
            name: params.name as string | undefined
          });
          return { data: list, success: true, total };
        }}
        rowKey="id"
        search={{ labelWidth: 'auto' }}
        scroll={{ x: 900 }}
        form={{
          syncToUrl: (values, type) => {
            if (type === 'get') {
              return { ...values };
            }
            return values;
          }
        }}
        pagination={{ pageSize: 5 }}
        dateFormatter="string"
        toolBarRender={() =>
          canManage
            ? [
                <Button
                  key="button"
                  icon={<PlusOutlined />}
                  onClick={() => {
                    setCreateModalOpen(true);
                  }}
                  type="primary"
                >
                  {t('pages.app_group.list.create')}
                </Button>
              ]
            : []
        }
      />
      <CreateModal
        open={createModalOpen}
        onCancel={() => {
          setCreateModalOpen(false);
        }}
        onFinish={async (values) => {
          const { success } = await createAppGroup({
            name: values.name as string,
            code: values.code as string,
            remark: values.remark
          });
          if (success) {
            message.success(t('app.create_success'));
          }
          actionRef.current?.reload();
          setCreateModalOpen(false);
          return true;
        }}
      />
      {id && (
        <UpdateModal
          open={updateModalOpen}
          id={id}
          onCancel={() => {
            setUpdateModalOpen(false);
          }}
          onFinish={async (values) => {
            const { success } = await updateAppGroup({
              id: values.id as string,
              name: values.name,
              code: values.code,
              remark: values.remark
            });
            if (success) {
              message.success(t('app.operation_success'));
              actionRef.current?.reload();
            }
            setUpdateModalOpen(false);
          }}
          afterClose={() => {
            setId(undefined);
          }}
        />
      )}
    </PageContainer>
  );
};

export default AppGroup;
