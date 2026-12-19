import { history } from '@@/core/history';
import { PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { PageContainer } from '@brainid/site-ui';
import type { UserGroupListResult } from '@brainid/api-client';
import { ProTable } from '@ant-design/pro-components';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { App, Button, Space, Table } from 'antd';
import { useRef, useState } from 'react';
import type { ReactElement } from 'react';

import AddUserGroup from './components/add-user-group';
import { createUserGroup, getUserGroupList, removeUserGroup } from '../user-list/requests';

const onDetailClick = (id: string): void => {
  history.push(`/account/user-group/detail?id=${id}&type=member`);
};

export const UserGroupList = (): ReactElement => {
  const t = useTranslation();
  const { message, modal } = App.useApp();
  const actionRef = useRef<ActionType>(undefined);
  const [addUserGroupVisible, setAddUserGroupVisible] = useState(false);
  const [loading, setLoading] = useState(false);

  const columns: ProColumns<UserGroupListResult>[] = [
    {
      title: t('pages.account.user_group_list.column.name'),
      dataIndex: 'name',
      ellipsis: true,
      fixed: 'left'
    },
    {
      title: t('pages.account.user_group_list.column.code'),
      dataIndex: 'code',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.user_group_list.column.remark'),
      dataIndex: 'remark',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.user_group_list.column.create_time'),
      dataIndex: 'createTime',
      valueType: 'dateTime',
      align: 'center',
      search: false,
      ellipsis: true
    },
    {
      title: t('pages.account.user_group_list.column.option'),
      valueType: 'option',
      key: 'option',
      width: 120,
      align: 'center',
      fixed: 'right',
      render: (_text, record) => (
        <Space>
          <a
            key="detail"
            onClick={() => {
              onDetailClick(record.id ?? '');
            }}
           href="#" onClickCapture={(event) => event.preventDefault()}>
            {t('app.detail')}
          </a>
          <a
            key="remove"
            style={{ color: 'red' }}
            onClick={() => {
              modal.error({
                title: t('pages.account.user_group_list.column.option.delete_title'),
                content: t('pages.account.user_group_list.column.option.delete_content'),
                okText: t('app.confirm'),
                okType: 'primary',
                cancelText: t('app.cancel'),
                centered: true,
                okCancel: true,
                onOk: async () => {
                  setLoading(true);
                  try {
                    const { success } = await removeUserGroup(record.id ?? '');
                    if (success) {
                      message.success(t('app.operation_success'));
                      actionRef.current?.reload();
                    }
                  } catch {
                    message.error(t('app.operation_failed'));
                  } finally {
                    setLoading(false);
                  }
                }
              });
            }}
           href="#" onClickCapture={(event) => event.preventDefault()}>
            {t('app.delete')}
          </a>
        </Space>
      )
    }
  ];

  return (
    <PageContainer content={t('pages.account.user_group_list.desc')}>
      <ProTable<UserGroupListResult>
        actionRef={actionRef}
        columns={columns}
        pagination={{
          size: 'small',
          defaultPageSize: 10,
          showSizeChanger: false
        }}
        rowKey="id"
        toolBarRender={() => [
          <Button
            key="create"
            type="primary"
            onClick={() => {
              setAddUserGroupVisible(true);
            }}
          >
            <PlusOutlined />
            {t('pages.account.user_group_list.create_button')}
          </Button>
        ]}
        loading={loading}
        onLoadingChange={(nextLoading) => {
          if (typeof nextLoading === 'boolean') {
            setLoading(nextLoading);
          }
        }}
        form={{
          syncToUrl: (values, type) => {
            if (type === 'get') {
              return { ...values };
            }
            return values;
          }
        }}
        request={async (params) => {
          const result = await getUserGroupList({
            current: params.current,
            pageSize: params.pageSize,
            name: params.name,
            code: params.code
          });
          return {
            data: result.list ?? [],
            success: true,
            total: result.pagination?.total ?? 0
          };
        }}
        rowSelection={{
          selections: [Table.SELECTION_ALL, Table.SELECTION_INVERT]
        }}
      />
      <AddUserGroup
        visible={addUserGroupVisible}
        onFinish={async (values) => {
          try {
            const { success } = await createUserGroup({
              name: values.name as string,
              code: values.code as string,
              remark: values.remark
            });
            actionRef.current?.reload();
            if (success) {
              message.success(t('app.operation_success'));
              setAddUserGroupVisible(false);
              return true;
            }
            return false;
          } catch {
            return false;
          }
        }}
        onCancel={() => {
          setAddUserGroupVisible(false);
        }}
      />
    </PageContainer>
  );
};

export default UserGroupList;
